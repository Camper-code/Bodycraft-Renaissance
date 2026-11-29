/* Adapted from distributed BODYCRAFT 1.4.1 TeammateFrames; original author Artem. */
package com.artem.dryline.client;

import com.artem.dryline.Guard;
import com.artem.dryline.client.DeepLineClient;
import com.artem.dryline.client.LineClient;
import com.mojang.blaze3d.platform.Window;
import dev.fieldlens.FieldLens;
import dev.fieldlens.LensGeometry;
import dev.fieldlens.MotionModel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import org.joml.Vector4fc;

public final class EnemyFrames {
    private static final int GREEN = 0xffef5350;
    private static final float NEAR = 0.06f;
    private static final double MIN_DISTANCE = 1.6;
    private static final double MAX_DISTANCE = 19.0;
    private static final Matrix4f VIEW_PROJECTION = new Matrix4f();
    private static final Vector4f[] CLIP_CORNERS = new Vector4f[8];
    private static final Vector4f CLIPPED = new Vector4f();
    private static final List<AABB> subjects = new ArrayList<AABB>();
    private static Camera camera;
    private static boolean recordedLens;

    private EnemyFrames() {
    }

    public static void begin(Camera activeCamera, Matrix4f view, Matrix4f projection) {
        Minecraft mc = Minecraft.getInstance();
        if (activeCamera != mc.gameRenderer.getMainCamera()) {
            return;
        }
        EnemyFrames.clear();
        if (QolClient.enemyFramesActive() && mc.screen == null && mc.player != null && mc.player.getTeam() != null) {
            camera = activeCamera;
            VIEW_PROJECTION.set((Matrix4fc)projection).mul((Matrix4fc)view);

        }
    }

    public static void capture(LivingEntity entity, float partialTick) {
        Vec3 eye;
        if (camera == null || !(entity instanceof Player) && !(entity instanceof Guard) || !entity.isAlive() || entity.isSpectator() || entity.isInvisible()) {
            return;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || entity == player || player.isAlliedTo((Entity)entity)) {
            return;
        }
        Vec3 offset = entity.getPosition(partialTick).subtract(entity.position());
        AABB bounds = entity.getBoundingBox().move(offset);
        if (EnemyFrames.inView(bounds, eye = camera.getPosition()) && EnemyFrames.visible(entity, bounds, eye)) {
            subjects.add(bounds.inflate(0.1, 0.045, 0.1).move(eye.reverse()));
        }
    }

    static boolean inView(AABB bounds, Vec3 eye) {
        double distance = bounds.getCenter().distanceTo(eye);
        if (distance < 1.6 || distance > QolClient.indicatorReach()) {
            return false;
        }
        AABB box = bounds.move(eye.reverse());
        float left = Float.POSITIVE_INFINITY;
        float bottom = Float.POSITIVE_INFINITY;
        float right = Float.NEGATIVE_INFINITY;
        float top = Float.NEGATIVE_INFINITY;
        boolean front = false;
        for (int i = 0; i < 8; ++i) {
            Vector4f point = VIEW_PROJECTION.transform(CLIPPED.set((float)((i & 1) == 0 ? box.minX : box.maxX), (float)((i & 2) == 0 ? box.minY : box.maxY), (float)((i & 4) == 0 ? box.minZ : box.maxZ), 1.0f));
            if (point.w < 0.06f) {
                left = Math.min(left, -1.0f);
                right = Math.max(right, 1.0f);
                bottom = Math.min(bottom, -1.0f);
                top = Math.max(top, 1.0f);
                continue;
            }
            front = true;
            float x = point.x / point.w;
            float y = point.y / point.w;
            left = Math.min(left, x);
            right = Math.max(right, x);
            bottom = Math.min(bottom, y);
            top = Math.max(top, y);
        }
        return front && left <= 1.0f && right >= -1.0f && bottom <= 1.0f && top >= -1.0f;
    }

    private static boolean visible(LivingEntity entity, AABB box, Vec3 eye) {
        Vec3 center = box.getCenter();
        if (EnemyFrames.unobstructed(entity, eye, center)) {
            return true;
        }
        if (EnemyFrames.unobstructed(entity, eye, new Vec3(center.x, box.minY + box.getYsize() * 0.93, center.z))) {
            return true;
        }
        double shoulder = (double)entity.getBbWidth() * 0.36;
        double y = box.minY + box.getYsize() * 0.77;
        for (int i = 0; i < 4; ++i) {
            Vec3 point = new Vec3(center.x + ((i & 1) == 0 ? -shoulder : shoulder), y, center.z + ((i & 2) == 0 ? -shoulder : shoulder));
            if (!EnemyFrames.unobstructed(entity, eye, point)) continue;
            return true;
        }
        return EnemyFrames.unobstructed(entity, eye, new Vec3(center.x, box.minY + box.getYsize() * 0.17, center.z));
    }

    private static boolean unobstructed(LivingEntity entity, Vec3 eye, Vec3 point) {
        return entity.level().clip(new ClipContext(eye, point, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, camera.getEntity())).getType() == HitResult.Type.MISS;
    }

    public static void useRecordedLens() {
        recordedLens = true;
    }

    static float distanceScale(double distance) {
        float fraction = (float)Mth.clamp((double)((distance - 1.6) / 3.4), (double)0.0, (double)1.0);
        return Mth.lerp((float)((float)Mth.smoothstep((double)fraction)), (float)0.7f, (float)1.0f);
    }

    private static Frame project(AABB box, double aspect) {
        for (int i = 0; i < CLIP_CORNERS.length; ++i) {
            VIEW_PROJECTION.transform(CLIP_CORNERS[i].set((float)((i & 1) == 0 ? box.minX : box.maxX), (float)((i & 2) == 0 ? box.minY : box.maxY), (float)((i & 4) == 0 ? box.minZ : box.maxZ), 1.0f));
        }
        float left = Float.POSITIVE_INFINITY;
        float bottom = Float.POSITIVE_INFINITY;
        float right = Float.NEGATIVE_INFINITY;
        float top = Float.NEGATIVE_INFINITY;
        for (int i = 0; i < CLIP_CORNERS.length; ++i) {
            Vector4f point = CLIP_CORNERS[i];
            if (point.w < 0.06f) {
                return null;
            }
            for (int edge = 0; edge < 4; ++edge) {
                Vector4f other;
                Vector4f vector4f = other = edge == 0 ? point : CLIP_CORNERS[i ^ 1 << edge - 1];
                if (edge != 0 && other.w >= 0.06f) continue;
                Vector4f clipped = edge == 0 ? point : CLIPPED.set((Vector4fc)point).lerp((Vector4fc)other, (point.w - 0.06f) / (point.w - other.w));
                float x = clipped.x / clipped.w;
                float y = clipped.y / clipped.w;
                if (recordedLens) {
                    double optics = FieldLens.settings().optics;
                    LensGeometry.Point screen = LensGeometry.displayRecorded((double)x, (double)y, (double)(FieldLens.profile().distortion * optics), (double)aspect, (MotionModel.Pose)FieldLens.RIG.pose, (double)optics);
                    x = (float)screen.x();
                    y = (float)screen.y();
                }
                left = Math.min(left, x);
                right = Math.max(right, x);
                bottom = Math.min(bottom, y);
                top = Math.max(top, y);
            }
        }
        if (left > right || bottom > top) {
            return null;
        }
        float inset = (1.0f - EnemyFrames.distanceScale(box.getCenter().length())) / 2.0f;
        float horizontal = (right - left) * inset;
        float vertical = (top - bottom) * inset;
        right -= horizontal;
        bottom += vertical;
        top -= vertical;
        if ((left += horizontal) > 1.0f || right < -1.0f || bottom > 1.0f || top < -1.0f) {
            return null;
        }
        return new Frame(0.5f + 0.5f * left, 0.5f - 0.5f * top, 0.5f + 0.5f * right, 0.5f - 0.5f * bottom);
    }

    public static void render(GuiGraphics gui) {
        Minecraft mc = Minecraft.getInstance();
        if (subjects.isEmpty() || !QolClient.enemyFramesActive() || mc.screen != null || mc.options.hideGui) {
            return;
        }
        Window window = mc.getWindow();
        int width = window.getWidth();
        int height = window.getHeight();
        int line = Math.max(1, width / 1800);
        gui.pose().pushPose();
        gui.pose().scale((float)gui.guiWidth() / (float)width, (float)gui.guiHeight() / (float)height, 1.0f);
        for (AABB subject : subjects) {
            Frame frame = EnemyFrames.project(subject, (double)width / (double)height);
            if (frame == null) continue;
            int left = Math.round(frame.left * (float)width);
            int right = Math.round(frame.right * (float)width);
            int top = Math.round(frame.top * (float)height);
            int bottom = Math.round(frame.bottom * (float)height);
            if (right - left < 3 || bottom - top < 3) continue;
            gui.fill(left, top, right, top + line, 0xffef5350);
            gui.fill(left, bottom - line, right, bottom, 0xffef5350);
            gui.fill(left, top + line, left + line, bottom - line, 0xffef5350);
            gui.fill(right - line, top + line, right, bottom - line, 0xffef5350);
        }
        gui.pose().popPose();
    }

    static void clear() {
        camera = null;
        recordedLens = false;
        subjects.clear();
    }

    static {
        Arrays.setAll(CLIP_CORNERS, index -> new Vector4f());
    }

    private record Frame(float left, float top, float right, float bottom) {
    }
}

