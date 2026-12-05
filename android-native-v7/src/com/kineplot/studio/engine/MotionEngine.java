package com.kineplot.studio.engine;

import com.kineplot.studio.model.ProjectModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * 100% Native KinePlot Motion, Easing, Entrance/Exit/Loop & Kinetic Text Engine (v7.2.0).
 * Full 1:1 parity with studio.html EASINGS (14), Entrances (18), Exits (12), Loops (10),
 * Kinetic Text Animations (14), Text Presets (11), and Auto-Choreograph.
 */
public final class MotionEngine {

    public static final String[] EASING_KEYS = {
            "easeInOutCubic", "easeOutExpo", "easeInExpo", "easeInOutExpo",
            "whipPan", "docDrift", "easeOutQuint", "easeOutBack",
            "easeInBack", "easeOutElastic", "easeOutBounce", "spring",
            "step", "linear"
    };
    public static final String[] EASING_LABELS = {
            "Smooth Cubic", "Snappy Expo Out", "Accel Expo In", "Drama Expo IO",
            "Whip Pan", "Doc Drift", "Silky Quint", "Overshoot Back",
            "Pull Back", "Elastic Spring", "Bounce", "Physics Spring",
            "Hard Step", "Linear"
    };

    public static final String[] ENTRANCE_KEYS = {
            "slam", "paperScrollUnroll", "paperDiamondPeel", "paperCornerPeel", "paperBurst",
            "paperRollLeft", "laserScanIn", "stampSlam", "paperUnfold", "whipLeft",
            "whipRight", "popBounce", "pop", "slideUp", "slideDown", "slideLeft", "slideRight",
            "fade", "zoomIn", "zoomOut", "flipX", "flipY", "swingIn",
            "glitchIn", "blurReveal", "wipeRight", "wipeDown", "spiralIn", "none"
    };
    public static final String[] ENTRANCE_LABELS = {
            "Card Slam", "3D Paper Scroll", "Diamond Peel", "Corner Curl", "Paper Burst",
            "Paper Roll R→L", "Laser Scan In", "Stamp Slam", "Paper Unfold", "Whip Left",
            "Whip Right", "Editorial Pop", "Pop", "Slide Up", "Slide Down", "From Right", "From Left",
            "Fade", "Crash Zoom", "Drop Zoom", "3D Flip X", "3D Flip Y", "Swing In",
            "Glitch In", "Blur Focus", "Wipe →", "Wipe ↓", "Spiral In", "Instant"
    };

    public static final String[] EXIT_KEYS = {
            "none", "fadeOut", "slideDown", "slideUp", "slideLeft", "slideRight",
            "zoomOut", "zoomIn", "flipOut", "glitchOut", "blurOut", "wipeOut"
    };
    public static final String[] EXIT_LABELS = {
            "None", "Fade Out", "Slide Down", "Slide Up", "Slide Left", "Slide Right",
            "Zoom Out", "Zoom Burst", "3D Flip Out", "Glitch Out", "Blur Out", "Wipe Out"
    };

    public static final String[] LOOP_KEYS = {
            "none", "float", "pendulum", "pulse", "breathe",
            "jitter", "glitch", "flicker", "orbit", "tilt3d"
    };
    public static final String[] LOOP_LABELS = {
            "None", "Float", "Pendulum", "Pulse", "Breathe",
            "Jitter", "Glitch", "Flicker", "Orbit", "3D Tilt"
    };

    public static final String[] TEXT_ANIM_KEYS = {
            "none", "letterPop", "whipBlur", "typewriter", "wordPop", "wordHighlight", "charSlideUp",
            "charCascade", "charWave", "glitchDecode", "redactedSweep", "trackingExpand",
            "elasticBounce", "blurFocus", "splitReveal", "counter"
    };
    public static final String[] TEXT_ANIM_LABELS = {
            "Static", "Vox Letter Pop", "Whip Blur", "Typewriter", "Word Pop", "Karaoke Box", "Line Rise",
            "Char Cascade", "Sine Wave", "Glitch Decode", "Redacted Sweep", "Tracking",
            "Elastic Bounce", "Focus Pull", "Split Reveal", "Counter 0→N"
    };

    // {key, label, font, sizeSp, colorHex, bgHex, accentHex, align, defaultAnim}
    public static final String[][] TEXT_PRESETS = {
            {"netflix",     "Netflix Doc Title",   "serif", "42", "#F8FAFC", "#00000000", "#E63946", "center", "trackingExpand"},
            {"breaking",    "Breaking News",       "sans",  "28", "#FFFFFF", "#FFB91C1C", "#FEF08A", "left",   "wordPop"},
            {"lowerThird",  "Doc Lower Third",     "sans",  "26", "#F8FAFC", "#EE0F172A", "#E63946", "left",   "charSlideUp"},
            {"typewriter",  "Case Typewriter",     "mono",  "26", "#F5F0E1", "#00000000", "#F4A261", "left",   "typewriter"},
            {"classified",  "Top Secret Header",   "mono",  "24", "#FCA5A5", "#EE180A0C", "#DC2626", "center", "redactedSweep"},
            {"vox",         "Editorial Highlight", "sans",  "32", "#090B0F", "#FFFDE047", "#EF4444", "left",   "wordHighlight"},
            {"chapter",     "Chapter Card (01)",   "serif", "40", "#F8FAFC", "#00000000", "#F4A261", "center", "splitReveal"},
            {"quote",       "Pull Quote",          "serif", "26", "#F3F6FB", "#E610141C", "#E63946", "left",   "blurFocus"},
            {"timestamp",   "CCTV Timestamp",      "mono",  "20", "#4ADE80", "#E605140C", "#22C55E", "left",   "typewriter"},
            {"handwritten", "Detective Marker",    "serif", "38", "#FEF08A", "#00000000", "#EF4444", "left",   "charWave"},
            {"neonCyber",   "Cyber Neon Glitch",   "mono",  "28", "#38BDF8", "#E607111E", "#38BDF8", "center", "glitchDecode"}
    };

    private MotionEngine() {}

    public static float ease(String name, float rawT) {
        float t = Math.max(0f, Math.min(1f, rawT));
        if (name == null) return easeInOutCubic(t);
        switch (name) {
            case "linear": return t;
            case "step": return t >= 1f ? 1f : 0f;
            case "easeOutExpo": return t >= 1f ? 1f : 1f - (float) Math.pow(2.0, -10.0 * t);
            case "easeInExpo": return t <= 0f ? 0f : (float) Math.pow(2.0, 10.0 * t - 10.0);
            case "easeInOutExpo":
                if (t <= 0f) return 0f;
                if (t >= 1f) return 1f;
                return t < 0.5f ? (float) Math.pow(2.0, 20.0 * t - 10.0) * 0.5f
                        : (2f - (float) Math.pow(2.0, -20.0 * t + 10.0)) * 0.5f;
            case "whipPan":
                return t < 0.5f ? 16f * t * t * t * t * t : 1f - (float) Math.pow(-2.0 * t + 2.0, 5.0) * 0.5f;
            case "docDrift":
                return (float) (0.5 - 0.5 * Math.cos(Math.PI * t));
            case "easeOutQuint":
                return 1f - (float) Math.pow(1.0 - t, 5.0);
            case "easeOutBack": {
                float c1 = 1.70158f, c3 = c1 + 1f;
                return 1f + c3 * (float) Math.pow(t - 1f, 3) + c1 * (float) Math.pow(t - 1f, 2);
            }
            case "easeInBack": {
                float c1 = 1.70158f, c3 = c1 + 1f;
                return c3 * t * t * t - c1 * t * t;
            }
            case "easeOutElastic": {
                if (t <= 0f || t >= 1f) return t;
                double c4 = (2.0 * Math.PI) / 3.0;
                return (float) (Math.pow(2.0, -10.0 * t) * Math.sin((t * 10.0 - 0.75) * c4) + 1.0);
            }
            case "easeOutBounce": {
                float n1 = 7.5625f, d1 = 2.75f;
                if (t < 1f / d1) return n1 * t * t;
                else if (t < 2f / d1) { float u = t - 1.5f / d1; return n1 * u * u + 0.75f; }
                else if (t < 2.5f / d1) { float u = t - 2.25f / d1; return n1 * u * u + 0.9375f; }
                else { float u = t - 2.625f / d1; return n1 * u * u + 0.984375f; }
            }
            case "spring":
                return (float) (1.0 - Math.exp(-6.0 * t) * Math.cos(12.0 * t));
            case "easeInOutCubic":
            default:
                return easeInOutCubic(t);
        }
    }

    private static float easeInOutCubic(float t) {
        return t < 0.5f ? 4f * t * t * t : 1f - (float) Math.pow(-2f * t + 2f, 3) * 0.5f;
    }

    /**
     * Evaluates full element pose at time t:
     * returns float[10]: [x, y, z, rot, scale, opacity, tiltX, tiltY, wipeRight(0..1), wipeDown(0..1)]
     */
    public static float[] evaluateElementPose(ProjectModel.BoardElement el, float t) {
        float rx = el.x, ry = el.y, rz = el.z, rrot = el.rotation;
        float rscale = Math.max(0.05f, el.scale);
        float rop = el.opacity;
        float rtx = el.tiltX, rty = el.tiltY;
        float wipeR = 1f, wipeD = 1f;

        if (!el.keyframes.isEmpty()) {
            List<ProjectModel.ElementKeyframe> kfs = el.keyframes;
            boolean sorted = true;
            for (int i = 1; i < kfs.size(); i++) {
                if (kfs.get(i).timeSec < kfs.get(i - 1).timeSec) { sorted = false; break; }
            }
            if (!sorted) {
                kfs = new ArrayList<>(el.keyframes);
                Collections.sort(kfs, Comparator.comparingDouble(k -> k.timeSec));
            }
            if (t <= kfs.get(0).timeSec) {
                ProjectModel.ElementKeyframe k = kfs.get(0);
                rx = k.x; ry = k.y; rz = k.z; rrot = k.rotation; rscale = k.scale; rop = k.opacity;
                rtx = k.tiltX; rty = k.tiltY;
            } else if (t >= kfs.get(kfs.size() - 1).timeSec) {
                ProjectModel.ElementKeyframe k = kfs.get(kfs.size() - 1);
                rx = k.x; ry = k.y; rz = k.z; rrot = k.rotation; rscale = k.scale; rop = k.opacity;
                rtx = k.tiltX; rty = k.tiltY;
            } else {
                for (int i = 0; i < kfs.size() - 1; i++) {
                    ProjectModel.ElementKeyframe a = kfs.get(i);
                    ProjectModel.ElementKeyframe b = kfs.get(i + 1);
                    if (t >= a.timeSec && t <= b.timeSec) {
                        float u = (t - a.timeSec) / Math.max(0.0001f, b.timeSec - a.timeSec);
                        float e = ease(b.easing, u);
                        rx = a.x + (b.x - a.x) * e;
                        ry = a.y + (b.y - a.y) * e;
                        rz = a.z + (b.z - a.z) * e;
                        rrot = a.rotation + (b.rotation - a.rotation) * e;
                        rscale = a.scale + (b.scale - a.scale) * e;
                        rop = a.opacity + (b.opacity - a.opacity) * e;
                        rtx = a.tiltX + (b.tiltX - a.tiltX) * e;
                        rty = a.tiltY + (b.tiltY - a.tiltY) * e;
                        break;
                    }
                }
            }
        }

        // 1. ENTRANCE ANIMATIONS (29 modes) — keep t==0 opening elements visible on frame 0!
        float dIn = Math.max(0.05f, el.animDur);
        float localIn = t - el.startSec;
        String inA = el.inAnim != null ? el.inAnim : "none";
        if (localIn >= 0f && localIn < dIn && !"none".equals(inA) && !(el.startSec <= 0.01f && t <= 0.001f)) {
            float u = Math.max(0f, Math.min(1f, localIn / dIn));
            float e = ease(el.inEase != null && !el.inEase.isEmpty() ? el.inEase : "easeOutExpo", u);
            float inv = 1f - e;
            switch (inA) {
                case "fade": rop *= e; break;
                case "pop": {
                    float back = ease("easeOutBack", u);
                    rscale *= Math.max(0.05f, back);
                    rop *= Math.min(1f, u * 2.6f);
                    break;
                }
                case "slam":
                    rscale *= (2.25f - 1.25f * e);
                    rop *= Math.min(1f, u * 3.5f);
                    break;
                case "slide_up":
                case "slideUp":
                    ry += inv * 165f; rop *= Math.min(1f, u * 2f); break;
                case "slideDown":
                    ry -= inv * 165f; rop *= Math.min(1f, u * 2f); break;
                case "slide_left":
                case "slideLeft":
                    rx += inv * 210f; rop *= Math.min(1f, u * 2f); break;
                case "slideRight":
                    rx -= inv * 210f; rop *= Math.min(1f, u * 2f); break;
                case "zoom":
                case "zoomIn":
                    rscale *= (0.28f + 0.72f * e); rop *= e; break;
                case "zoomOut":
                    rscale *= (1.65f - 0.65f * e); rop *= e; break;
                case "flipX":
                    rtx += inv * 85f; rop *= Math.min(1f, u * 2.2f); break;
                case "flipY":
                    rty += inv * 85f; rop *= Math.min(1f, u * 2.2f); break;
                case "swingIn":
                    rrot += (float) Math.sin(u * Math.PI * 2.5f) * inv * 32f;
                    rop *= Math.min(1f, u * 2.5f);
                    break;
                case "glitchIn":
                    rx += (float) Math.sin(u * 48f) * inv * 24f;
                    rop *= (u > 0.15f && ((int) (u * 24)) % 3 == 0) ? 0.35f : Math.min(1f, u * 2f);
                    break;
                case "blurReveal":
                    rscale *= (1.12f - 0.12f * e); rop *= e; break;
                case "wipeRight":
                case "paperRollLeft":
                case "paperScrollUnroll":
                    wipeR = Math.max(0.01f, e); break;
                case "wipeDown":
                case "laserScanIn":
                    wipeD = Math.max(0.01f, e); break;
                case "paperDiamondPeel":
                case "paperCornerPeel":
                case "paperUnfold":
                    rtx += inv * 36f; rty -= inv * 28f; rscale *= (0.45f + 0.55f * e); rop *= Math.min(1f, u * 2.5f); break;
                case "paperBurst":
                    rscale *= (0.18f + 0.82f * ease("easeOutBack", u)); rrot += inv * 14f; rop *= Math.min(1f, u * 3f); break;
                case "stampSlam":
                    rscale *= (2.5f - 1.5f * e); rrot -= inv * 12f; rop *= Math.min(1f, u * 4f); break;
                case "whipLeft":
                    rx += inv * 320f; rop *= Math.min(1f, u * 2.5f); break;
                case "whipRight":
                    rx -= inv * 320f; rop *= Math.min(1f, u * 2.5f); break;
                case "popBounce":
                    rscale *= Math.max(0.05f, ease("easeOutElastic", u)); rop *= Math.min(1f, u * 3f); break;
                case "spiralIn":
                    rrot += inv * 180f; rscale *= (0.15f + 0.85f * e); rop *= e; break;
            }
        }

        // 2. EXIT ANIMATIONS (12 modes)
        float dOut = Math.max(0.05f, el.exitDur > 0.02f ? el.exitDur : el.animDur);
        float localOut = el.endSec - t;
        String outA = el.outAnim != null ? el.outAnim : "none";
        if (localOut >= 0f && localOut < dOut && !"none".equals(outA)) {
            float u = Math.max(0f, Math.min(1f, localOut / dOut)); // 1 -> 0 as leaving
            float e = ease("easeInOutCubic", u);
            float inv = 1f - e;
            switch (outA) {
                case "fade":
                case "fadeOut": rop *= e; break;
                case "slideDown": ry += inv * 155f; rop *= e; break;
                case "slideUp": ry -= inv * 155f; rop *= e; break;
                case "slideLeft": rx -= inv * 195f; rop *= e; break;
                case "slideRight": rx += inv * 195f; rop *= e; break;
                case "zoom":
                case "zoomOut": rscale *= (0.35f + 0.65f * e); rop *= e; break;
                case "zoomIn": rscale *= (1f + inv * 0.85f); rop *= e; break;
                case "flipOut": rty += inv * 85f; rop *= e; break;
                case "glitchOut": rx += (float) Math.sin(inv * 46f) * inv * 26f; rop *= e; break;
                case "blurOut": rscale *= (1f + inv * 0.14f); rop *= e; break;
                case "wipeOut": wipeR = Math.max(0.01f, e); break;
            }
        }

        // 3. CONTINUOUS LOOP ANIMATIONS (10 modes)
        String loopA = el.loopAnim != null ? el.loopAnim : "none";
        if (!"none".equals(loopA)) {
            float spd = Math.max(0.1f, el.loopSpeed);
            float amp = Math.max(0.1f, el.loopIntensity);
            float phase = (t - el.startSec) * spd;
            switch (loopA) {
                case "float":
                    ry += (float) Math.sin(phase * 2.1f) * 11f * amp;
                    rrot += (float) Math.cos(phase * 1.4f) * 1.8f * amp;
                    break;
                case "pendulum":
                    rrot += (float) Math.sin(phase * 2.4f) * 7.5f * amp;
                    break;
                case "pulse":
                    rscale *= 1f + (float) Math.sin(phase * 4.2f) * 0.055f * amp;
                    break;
                case "breathe":
                    rscale *= 1f + (float) Math.sin(phase * 1.7f) * 0.032f * amp;
                    break;
                case "jitter":
                    rx += (float) Math.sin(phase * 29f) * 3.5f * amp;
                    ry += (float) Math.cos(phase * 23f) * 3.5f * amp;
                    break;
                case "glitch": {
                    float g = (float) Math.sin(phase * 7.3f);
                    if (g > 0.86f) {
                        rx += (float) Math.cos(phase * 67f) * 14f * amp;
                        rop *= 0.72f;
                    }
                    break;
                }
                case "flicker":
                    rop *= (0.78f + 0.22f * (float) Math.abs(Math.sin(phase * 15f + Math.cos(phase * 7f))));
                    break;
                case "orbit":
                    rx += (float) Math.cos(phase * 1.8f) * 16f * amp;
                    ry += (float) Math.sin(phase * 1.8f) * 10f * amp;
                    break;
                case "tilt3d":
                    rtx += (float) Math.sin(phase * 1.9f) * 12f * amp;
                    rty += (float) Math.cos(phase * 1.5f) * 16f * amp;
                    break;
            }
        }

        return new float[]{rx, ry, rz, rrot, Math.max(0.02f, rscale), Math.max(0f, Math.min(1f, rop)), rtx, rty, wipeR, wipeD};
    }

    /**
     * Auto-Choreograph: builds a broadcast documentary 3D camera tour visiting every visible element!
     */
    public static int autoChoreograph(ProjectModel.Project proj) {
        List<ProjectModel.BoardElement> targets = new ArrayList<>();
        for (ProjectModel.BoardElement e : proj.elements) {
            if (!e.visible) continue;
            if ("highlighter".equals(e.type) || "arrow".equals(e.type) || "marker_circle".equals(e.type) || "marker".equals(e.type)) continue;
            targets.add(e);
        }
        if (targets.isEmpty()) return 0;
        Collections.sort(targets, Comparator.comparingDouble((ProjectModel.BoardElement e) -> e.startSec)
                .thenComparingDouble(e -> e.x));

        proj.cameraKeyframes.clear();

        // Wide establishing intro at t=0
        ProjectModel.CameraKeyframe intro = new ProjectModel.CameraKeyframe();
        intro.timeSec = 0f;
        intro.posX = 0f; intro.posY = 0f; intro.depthZ = 680f; intro.zoom = 0.88f;
        intro.yawY = proj.is3D ? -4f : 0f; intro.pitchX = proj.is3D ? 3f : 0f;
        intro.easing = "easeInOutCubic";
        proj.cameraKeyframes.add(intro);

        float usableDur = Math.max(4f, proj.durationSec - 2.2f);
        float step = usableDur / Math.max(1, targets.size());
        for (int i = 0; i < targets.size(); i++) {
            ProjectModel.BoardElement el = targets.get(i);
            float t = Math.min(proj.durationSec - 1.2f, 1.0f + i * step);
            ProjectModel.CameraKeyframe kf = new ProjectModel.CameraKeyframe();
            kf.timeSec = t;
            kf.posX = el.x;
            kf.posY = el.y;
            kf.depthZ = 650f;
            kf.zoom = 1.48f + (i % 2 == 0 ? 0.14f : 0f);
            kf.spinZ = Math.max(-7f, Math.min(7f, el.rotation * 0.35f));
            kf.yawY = proj.is3D ? ((i % 2 == 0) ? 7f : -7f) : 0f;
            kf.pitchX = proj.is3D ? 4.5f : 0f;
            kf.easing = (i % 3 == 0) ? "easeOutExpo" : "easeInOutCubic";
            proj.cameraKeyframes.add(kf);
        }

        // Final pull-back reveal at end
        ProjectModel.CameraKeyframe outro = new ProjectModel.CameraKeyframe();
        outro.timeSec = proj.durationSec;
        outro.posX = 0f; outro.posY = 0f; outro.depthZ = 700f; outro.zoom = 0.92f;
        outro.yawY = proj.is3D ? 3f : 0f; outro.pitchX = proj.is3D ? 2f : 0f;
        outro.easing = "docDrift";
        proj.cameraKeyframes.add(outro);
        return proj.cameraKeyframes.size();
    }
}
