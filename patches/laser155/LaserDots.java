package com.artem.dryline.client;

import com.artem.dryline.client.LineClient;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import dev.fieldlens.FieldLens;
import dev.fieldlens.LensGeometry;
import dev.fieldlens.MotionModel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;

public final class LaserDots {
    private static final int MAX_WORLD_BEAMS = 8;
    private static final int RIM_POINTS = 16;
    private static final double[] RIM_X = new double[17];
    private static final double[] RIM_Y = new double[17];
    private static final List<Beam> worldBeams = new ArrayList<Beam>(8);
    private static final List<Beam> handBeams = new ArrayList<Beam>(2);
    private static final Matrix4f identity = new Matrix4f();
    private static final Matrix4f worldViewProjection = new Matrix4f();
    private static final Matrix4f worldFromClip = new Matrix4f();
    private static final Matrix4f worldFromView = new Matrix4f();
    private static final Matrix4f emitterTransform = new Matrix4f();
    private static final Matrix4f restoreProjection = new Matrix4f();
    private static Camera camera;
    private static boolean renderingWorld;
    private static boolean renderingHands;
    private static boolean recordedLens;
    private static Pending pending;

    private LaserDots() {
    }

    public static void beginWorld(Camera activeCamera, Matrix4f view, Matrix4f projection) {
        if (activeCamera != Minecraft.getInstance().gameRenderer.getMainCamera()) {
            return;
        }
        camera = LineClient.hasArenaHud() ? activeCamera : null;
        renderingWorld = camera != null;
        recordedLens = false;
        pending = null;
        worldBeams.clear();
        if (renderingWorld) {
            worldViewProjection.set((Matrix4fc)projection).mul((Matrix4fc)view);
            worldViewProjection.invert(worldFromClip);
            view.invert(worldFromView);
        }
    }

    public static void useRecordedLens() {
        recordedLens = true;
    }

    public static void beginHands() {
        renderingHands = camera != null && camera.getEntity() == Minecraft.getInstance().player;
        pending = null;
        handBeams.clear();
    }

    public static void prepare(PoseStack pose, List<BedrockPart> path, int color, float length, boolean firstPerson) {
        if ((firstPerson ? renderingHands : renderingWorld) && path != null && !path.isEmpty()) {
            pending = new Pending(pose, path, color & 0xFFFFFF, Math.min(length, 96.0f), firstPerson);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static boolean replaceBeam(PoseStack pose, List<BedrockPart> path) {
        Pending laser = pending;
        pending = null;
        if (laser == null || laser.pose != pose || laser.path != path) {
            return false;
        }
        List<Beam> target = laser.firstPerson ? handBeams : worldBeams;
        if (target.size() >= (laser.firstPerson ? 2 : 8)) {
            return true;
        }
        pose.pushPose();
        try {
            for (BedrockPart part : path) {
                part.translateAndRotateAndScale(pose);
            }
            emitterTransform.set((Matrix4fc)RenderSystem.getModelViewMatrix()).mul((Matrix4fc)pose.last().pose());
        }
        finally {
            pose.popPose();
        }
        Vec3 emitterOnScreen = null;
        if (laser.firstPerson) {
            emitterTransform.mulLocal((Matrix4fc)RenderSystem.getProjectionMatrix());
            emitterOnScreen = LaserDots.project(emitterTransform, Vec3.ZERO);
            if (emitterOnScreen == null) {
                return true;
            }
            emitterTransform.mulLocal((Matrix4fc)worldFromClip);
        } else {
            emitterTransform.mulLocal((Matrix4fc)worldFromView);
        }
        Vector3f source = emitterTransform.transformProject(new Vector3f());
        Vector3f forward = emitterTransform.transformProject(new Vector3f(0.0f, 0.0f, -1.0f)).sub((Vector3fc)source);
        if (!source.isFinite() || !forward.isFinite() || forward.lengthSquared() < 1.0E-8f || source.lengthSquared() > 2304.0f) {
            return true;
        }
        Vec3 origin = new Vec3((double)source.x, (double)source.y, (double)source.z);
        Vec3 direction = new Vec3((double)forward.x, (double)forward.y, (double)forward.z).normalize();
        if (laser.firstPerson && recordedLens) {
            double aspect = (double) Minecraft.getInstance().getWindow().getWidth() / Minecraft.getInstance().getWindow().getHeight();
            // View-model hands are not lens-warped. Map their emitter and local
            // barrel tangent back through the recorded lens before world tracing.
            Vec3 next = origin.add(direction.scale(0.0001));
            Vec3 corrected = handToWorld(origin, aspect);
            Vec3 correctedNext = handToWorld(next, aspect);
            if (corrected != null && correctedNext != null) {
                Vec3 tangent = correctedNext.subtract(corrected);
                if (tangent.lengthSqr() > 1e-12) {
                    origin = corrected;
                    direction = tangent.scale(1.0 / Math.sqrt(tangent.lengthSqr()));
                }
            }
        }
        for (Beam beam : target) {
            if (!(beam.origin.distanceToSqr(origin) < 0.01) || !(beam.direction.dot(direction) > 0.998)) continue;
            return true;
        }
        target.add(new Beam(origin, direction, laser.color, laser.length, emitterOnScreen));
        return true;
    }

    public static void finishWorld(Camera activeCamera, Matrix4f view, Matrix4f projection) {
        if (!renderingWorld || activeCamera != camera) {
            return;
        }
        renderingWorld = false;
        pending = null;
        if (worldBeams.isEmpty()) {
            return;
        }
        BufferBuilder builder = LaserDots.mesh();
        for (Beam beam : worldBeams) {
            Trace hit = LaserDots.trace(beam);
            LaserDots.ribbon(builder, beam.origin, hit.end, beam.origin.cross(hit.end).normalize().scale(0.0035), beam.color);
            if (hit.block.getType() == HitResult.Type.MISS) continue;
            Direction side = hit.block.getDirection();
            double radius = Math.min(0.036 + hit.end.length() * 0.0013, 0.09);
            Vec3 u = side.getAxis().isVertical() ? new Vec3(1.0, 0.0, 0.0) : new Vec3((double)side.getStepZ(), 0.0, (double)(-side.getStepX()));
            Vec3 v = side.getAxis().isVertical() ? new Vec3(0.0, 0.0, 1.0) : new Vec3(0.0, 1.0, 0.0);
            LaserDots.dot(builder, hit.end, u.scale(radius), v.scale(radius), beam.color);
        }
        LaserDots.draw(builder, view, projection);
        worldBeams.clear();
    }

    public static void finishHands() {
        renderingHands = false;
        pending = null;
        if (handBeams.isEmpty()) {
            return;
        }
        Window window = Minecraft.getInstance().getWindow();
        double aspect = (double)window.getWidth() / (double)window.getHeight();
        BufferBuilder builder = LaserDots.mesh();
        for (Beam beam : handBeams) {
            Vec3 end;
            boolean surface;
            Trace hit = LaserDots.trace(beam);
            boolean bl = surface = hit.block.getType() != HitResult.Type.MISS;
            if (surface && !LaserDots.visibleFromCamera(hit.end) || (end = LaserDots.recordedPosition(hit.end, aspect)) == null) continue;
            Vec3 rawStart = LaserDots.project(worldViewProjection, beam.origin);
            Vec3 rawEnd = LaserDots.project(worldViewProjection, hit.end);
            if (rawStart == null || rawEnd == null) continue;
            Vec3 start = beam.emitterOnScreen;
            double halfWidth = 1.15 / window.getHeight();
            // A straight physical ray is generally a curve after the lens.
            // Interpolate in unwarped NDC, not world distance, for uniform
            // screen-space tessellation even when the target is far away.
            int segments = recordedLens ? 32 : 1;
            for (int i = 1; i <= segments; i++) {
                Vec3 sample = recordedScreen(rawStart.lerp(rawEnd, (double)i / segments), aspect);
                Vec3 across = new Vec3(-(sample.y - start.y), (sample.x - start.x) * aspect, 0).normalize();
                LaserDots.ribbon(builder, start, sample, across.multiply(halfWidth / aspect, halfWidth, 0), beam.color, (double)(i - 1) / segments, (double)i / segments);
                start = sample;
            }
            if (!surface) continue;
            double radius = Math.max(3.8 / (double)window.getHeight(), 0.0044);
            LaserDots.dot(builder, end, new Vec3(radius / aspect, 0.0, 0.0), new Vec3(0.0, radius, 0.0), beam.color);
        }
        LaserDots.draw(builder, identity, identity);
        handBeams.clear();
    }

    private static Vec3 recordedPosition(Vec3 point, double aspect) {
        Vec3 screen = LaserDots.project(worldViewProjection, point);
        return recordedScreen(screen, aspect);
    }

    private static Vec3 recordedScreen(Vec3 screen, double aspect) {
        if (screen == null || !recordedLens) {
            return screen;
        }
        double optics = FieldLens.settings().optics;
        LensGeometry.Point recorded = LensGeometry.displayRecorded((double)screen.x, (double)screen.y, (double)(FieldLens.profile().distortion * optics), (double)aspect, (MotionModel.Pose)FieldLens.RIG.pose, (double)optics);
        return new Vec3(recorded.x(), recorded.y(), screen.z);
    }

    private static Vec3 handToWorld(Vec3 point, double aspect) {
        // Use doubles for the small local-tangent differential.
        org.joml.Matrix4d vp = new org.joml.Matrix4d(worldViewProjection);
        org.joml.Vector4d clip = vp.transform(new org.joml.Vector4d(point.x, point.y, point.z, 1));
        if (!clip.isFinite() || clip.w < .001) return null;
        double x = clip.x / clip.w, y = clip.y / clip.w, z = clip.z / clip.w;
        double optics = FieldLens.settings().optics;
        double k = FieldLens.profile().distortion * optics;
        LensGeometry.Point source = LensGeometry.sample(x, y, k, aspect);
        LensGeometry.Point shift = LensGeometry.frameShift(FieldLens.RIG.pose, optics, aspect);
        double sx = Math.clamp(FieldLens.RIG.pose.roll(), -4, 4) * .00016;
        double sy = Math.clamp(FieldLens.RIG.pose.pitch(), -4, 4) * .00012;
        org.joml.Vector3d world = vp.invert().transformProject(new org.joml.Vector3d(
            source.x() + shift.x() + sx * y, source.y() + shift.y() + sy * y, z));
        return world.isFinite() ? new Vec3(world.x, world.y, world.z) : null;
    }

    private static Vec3 project(Matrix4f transform, Vec3 point) {
        Vector4f clip = transform.transform(new Vector4f((float)point.x, (float)point.y, (float)point.z, 1.0f));
        if (!clip.isFinite() || clip.w < 0.001f) {
            return null;
        }
        return new Vec3((double)(clip.x / clip.w), (double)(clip.y / clip.w), (double)(clip.z / clip.w));
    }

    private static Trace trace(Beam beam) {
        Vec3 eye = camera.getPosition();
        Vec3 start = eye.add(beam.origin);
        Vec3 end = start.add(beam.direction.scale((double)beam.length));
        BlockHitResult hit = LaserDots.clip(start, end);
        Vec3 relative = hit.getLocation().subtract(eye);
        return new Trace(hit, relative.subtract(beam.direction.scale(0.008)));
    }

    private static boolean visibleFromCamera(Vec3 end) {
        Vec3 eye = camera.getPosition();
        BlockHitResult obstruction = LaserDots.clip(eye, eye.add(end));
        return obstruction.getType() == HitResult.Type.MISS || obstruction.getLocation().distanceToSqr(eye.add(end)) < 0.0012250000000000002;
    }

    private static BlockHitResult clip(Vec3 start, Vec3 end) {
        return Minecraft.getInstance().level.clip(new ClipContext(start, end, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, CollisionContext.empty()));
    }

    private static BufferBuilder mesh() {
        return Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
    }

    private static void ribbon(BufferBuilder mesh, Vec3 start, Vec3 end, Vec3 width, int color) {
        ribbon(mesh, start, end, width, color, 0, 1);
    }

    private static void ribbon(BufferBuilder mesh, Vec3 start, Vec3 end, Vec3 width, int color, double t0, double t1) {
        Vec3 a = start.add(width);
        Vec3 b = start.subtract(width);
        Vec3 c = end.add(width);
        Vec3 d = end.subtract(width);
        int near = ((int)Math.round(207 - 48 * t0) << 24) | color;
        int far = ((int)Math.round(207 - 48 * t1) << 24) | color;
        LaserDots.vertex(mesh, a, near);
        LaserDots.vertex(mesh, b, near);
        LaserDots.vertex(mesh, c, far);
        LaserDots.vertex(mesh, c, far);
        LaserDots.vertex(mesh, b, near);
        LaserDots.vertex(mesh, d, far);
    }

    private static void dot(BufferBuilder mesh, Vec3 center, Vec3 u, Vec3 v, int color) {
        for (int i = 0; i < 16; ++i) {
            LaserDots.vertex(mesh, center, 0xFF000000 | color);
            LaserDots.rim(mesh, center, u, v, i, color);
            LaserDots.rim(mesh, center, u, v, i + 1, color);
        }
    }

    private static void rim(BufferBuilder mesh, Vec3 center, Vec3 u, Vec3 v, int i, int color) {
        double cos = RIM_X[i];
        double sin = RIM_Y[i];
        mesh.addVertex((float)(center.x + u.x * cos + v.x * sin), (float)(center.y + u.y * cos + v.y * sin), (float)(center.z + u.z * cos + v.z * sin)).setColor(color);
    }

    private static void vertex(BufferBuilder mesh, Vec3 point, int color) {
        mesh.addVertex((float)point.x, (float)point.y, (float)point.z).setColor(color);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void draw(BufferBuilder builder, Matrix4f view, Matrix4f projection) {
        MeshData mesh = builder.build();
        if (mesh == null) {
            return;
        }
        Matrix4fStack modelView = RenderSystem.getModelViewStack();
        VertexSorting sorting = RenderSystem.getVertexSorting();
        ShaderInstance shader = RenderSystem.getShader();
        restoreProjection.set((Matrix4fc)RenderSystem.getProjectionMatrix());
        modelView.pushMatrix().set((Matrix4fc)view);
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix((Matrix4f)projection, (VertexSorting)VertexSorting.DISTANCE_TO_ORIGIN);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask((boolean)false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        try {
            BufferUploader.drawWithShader((MeshData)mesh);
        }
        finally {
            RenderSystem.setShader(() -> shader);
            RenderSystem.disableBlend();
            RenderSystem.enableCull();
            RenderSystem.depthMask((boolean)true);
            modelView.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix((Matrix4f)restoreProjection, (VertexSorting)sorting);
        }
    }

    static {
        for (int i = 0; i <= 16; ++i) {
            double angle = Math.PI * 2 * (double)i / 16.0;
            LaserDots.RIM_X[i] = Math.cos(angle);
            LaserDots.RIM_Y[i] = Math.sin(angle);
        }
    }

    private record Pending(PoseStack pose, List<BedrockPart> path, int color, float length, boolean firstPerson) {
    }

    private record Beam(Vec3 origin, Vec3 direction, int color, float length, Vec3 emitterOnScreen) {
    }

    private record Trace(BlockHitResult block, Vec3 end) {
    }
}

