package com.kineplot.studio.model;

import com.kineplot.studio.engine.MotionEngine;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * 100% Native KinePlot Studio 3D Project Model (v7.2.0 — Full Web App Feature Parity).
 */
public class ProjectModel {

    public static class CameraState {
        public float posX = 0f;
        public float posY = 0f;
        public float depthZ = 650f;
        public float zoom = 1.0f;
        public float spinZ = 0f;
        public float yawY = 0f;
        public float pitchX = 0f;
        public float fov = 55f;
        public float dof = 0f;
        public float nearBlur = 80f;
        public float focusRange = 1400f;
        public float fadeRange = 450f;

        public CameraState copy() {
            CameraState c = new CameraState();
            c.posX = posX; c.posY = posY; c.depthZ = depthZ;
            c.zoom = zoom; c.spinZ = spinZ; c.yawY = yawY; c.pitchX = pitchX;
            c.fov = fov; c.dof = dof;
            c.nearBlur = nearBlur; c.focusRange = focusRange; c.fadeRange = fadeRange;
            return c;
        }
    }

    public static class CameraKeyframe extends CameraState {
        public String id = UUID.randomUUID().toString().substring(0, 8);
        public float timeSec = 0f;
        public String easing = "easeInOutCubic";

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id); o.put("timeSec", timeSec); o.put("easing", easing);
            o.put("posX", posX); o.put("posY", posY); o.put("depthZ", depthZ);
            o.put("zoom", zoom); o.put("spinZ", spinZ); o.put("yawY", yawY); o.put("pitchX", pitchX);
            o.put("fov", fov); o.put("dof", dof);
            o.put("nearBlur", nearBlur); o.put("focusRange", focusRange); o.put("fadeRange", fadeRange);
            return o;
        }

        public static CameraKeyframe fromJson(JSONObject o) {
            CameraKeyframe k = new CameraKeyframe();
            k.id = o.optString("id", k.id);
            k.timeSec = (float) o.optDouble("timeSec", 0.0);
            k.easing = o.optString("easing", "easeInOutCubic");
            k.posX = (float) o.optDouble("posX", 0.0);
            k.posY = (float) o.optDouble("posY", 0.0);
            k.depthZ = (float) o.optDouble("depthZ", 650.0);
            k.zoom = (float) o.optDouble("zoom", 1.0);
            k.spinZ = (float) o.optDouble("spinZ", 0.0);
            k.yawY = (float) o.optDouble("yawY", 0.0);
            k.pitchX = (float) o.optDouble("pitchX", 0.0);
            k.fov = (float) o.optDouble("fov", 55.0);
            k.dof = (float) o.optDouble("dof", 0.0);
            k.nearBlur = (float) o.optDouble("nearBlur", 80.0);
            k.focusRange = (float) o.optDouble("focusRange", 1400.0);
            k.fadeRange = (float) o.optDouble("fadeRange", 450.0);
            return k;
        }
    }

    public static class ElementKeyframe {
        public float timeSec = 0f;
        public float x, y, z, rotation, scale = 1f, opacity = 1f, tiltX = 0f, tiltY = 0f;
        public String easing = "easeInOutCubic";

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("timeSec", timeSec); o.put("x", x); o.put("y", y); o.put("z", z);
            o.put("rotation", rotation); o.put("scale", scale); o.put("opacity", opacity);
            o.put("tiltX", tiltX); o.put("tiltY", tiltY); o.put("easing", easing);
            return o;
        }

        public static ElementKeyframe fromJson(JSONObject o) {
            ElementKeyframe k = new ElementKeyframe();
            k.timeSec = (float) o.optDouble("timeSec", 0.0);
            k.x = (float) o.optDouble("x", 0.0);
            k.y = (float) o.optDouble("y", 0.0);
            k.z = (float) o.optDouble("z", 0.0);
            k.rotation = (float) o.optDouble("rotation", 0.0);
            k.scale = (float) o.optDouble("scale", 1.0);
            k.opacity = (float) o.optDouble("opacity", 1.0);
            k.tiltX = (float) o.optDouble("tiltX", 0.0);
            k.tiltY = (float) o.optDouble("tiltY", 0.0);
            k.easing = o.optString("easing", "easeInOutCubic");
            return k;
        }
    }

    public static class AudioClip {
        public String id = "aud_" + UUID.randomUUID().toString().substring(0, 8);
        public String title = "Voiceover";
        public String trackType = "vo"; // "vo" or "music"
        public String uri = "";
        public float startSec = 0f;
        public float endSec = 10f;
        public float sourceOffset = 0f;
        public float volume = 1f;
        public float speed = 1f;
        public float pan = 0f;
        public float fadeInSec = 0f;
        public float fadeOutSec = 0f;
        public String fadeCurve = "scurve"; // linear, exp, scurve
        public boolean muted = false;
        public boolean solo = false;
        public boolean loop = false;
        public boolean autoDuck = true;
        public float duckAmount = 0.65f; // ducks music down by 65% during VO
        public String eqPreset = "flat"; // flat, vocalDock, warmCinema, muffled, vintage, bassBoost

        public AudioClip copy() {
            AudioClip a = new AudioClip();
            a.title = title; a.trackType = trackType; a.uri = uri;
            a.startSec = startSec; a.endSec = endSec; a.sourceOffset = sourceOffset;
            a.volume = volume; a.speed = speed; a.pan = pan;
            a.fadeInSec = fadeInSec; a.fadeOutSec = fadeOutSec; a.fadeCurve = fadeCurve;
            a.muted = muted; a.solo = solo; a.loop = loop;
            a.autoDuck = autoDuck; a.duckAmount = duckAmount; a.eqPreset = eqPreset;
            return a;
        }

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id); o.put("title", title); o.put("trackType", trackType); o.put("uri", uri);
            o.put("startSec", startSec); o.put("endSec", endSec); o.put("sourceOffset", sourceOffset);
            o.put("volume", volume); o.put("speed", speed); o.put("pan", pan);
            o.put("fadeInSec", fadeInSec); o.put("fadeOutSec", fadeOutSec); o.put("fadeCurve", fadeCurve);
            o.put("muted", muted); o.put("solo", solo); o.put("loop", loop);
            o.put("autoDuck", autoDuck); o.put("duckAmount", duckAmount); o.put("eqPreset", eqPreset);
            return o;
        }

        public static AudioClip fromJson(JSONObject o) {
            AudioClip a = new AudioClip();
            a.id = o.optString("id", a.id);
            a.title = o.optString("title", "Audio");
            a.trackType = o.optString("trackType", "vo");
            a.uri = o.optString("uri", "");
            a.startSec = (float) o.optDouble("startSec", 0.0);
            a.endSec = (float) o.optDouble("endSec", 10.0);
            a.sourceOffset = (float) o.optDouble("sourceOffset", 0.0);
            a.volume = (float) o.optDouble("volume", 1.0);
            a.speed = (float) o.optDouble("speed", 1.0);
            a.pan = (float) o.optDouble("pan", 0.0);
            a.fadeInSec = (float) o.optDouble("fadeInSec", 0.0);
            a.fadeOutSec = (float) o.optDouble("fadeOutSec", 0.0);
            a.fadeCurve = o.optString("fadeCurve", "scurve");
            a.muted = o.optBoolean("muted", false);
            a.solo = o.optBoolean("solo", false);
            a.loop = o.optBoolean("loop", false);
            a.autoDuck = o.optBoolean("autoDuck", true);
            a.duckAmount = (float) o.optDouble("duckAmount", 0.65);
            a.eqPreset = o.optString("eqPreset", "flat");
            return a;
        }
    }

    public static class TimelineMarker {
        public float timeSec = 0f;
        public String label = "Beat";
        public int color = 0xFFFBBF24;

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("timeSec", timeSec); o.put("label", label); o.put("color", color);
            return o;
        }

        public static TimelineMarker fromJson(JSONObject o) {
            TimelineMarker m = new TimelineMarker();
            m.timeSec = (float) o.optDouble("timeSec", 0.0);
            m.label = o.optString("label", "Beat");
            m.color = o.optInt("color", 0xFFFBBF24);
            return m;
        }
    }

    public static class BoardElement {
        public String id = "el_" + UUID.randomUUID().toString().substring(0, 8);
        // polaroid, image, video, suspect, dossier, newspaper, sticky, stamp, audio_card/wiretap, radar/map, marker_circle/marker, highlighter, arrow, text, shape3d, connector
        public String type = "sticky";
        public String title = "NEW NOTE";
        public String body = "Investigation detail...";
        public String subtitle = "";
        public float x = 0f;
        public float y = 0f;
        public float z = 0f;
        public float width = 280f;
        public float height = 220f;
        public float rotation = 0f;
        public float tiltX = 0f;
        public float tiltY = 0f;
        public float scale = 1f;
        public float skewX = 0f;
        public float opacity = 1f;
        public float startSec = 0f;
        public float endSec = 12f;

        // Motion & Animations (18 In, 12 Out, 10 Loop, 14 Easing)
        public String inAnim = "pop";
        public String inEase = "easeOutExpo";
        public String outAnim = "none";
        public float animDur = 0.45f;
        public float exitDur = 0.40f;
        public String loopAnim = "none";
        public float loopSpeed = 1.0f;
        public float loopIntensity = 1.0f;

        // Attachments & Visual Styling (12 Pins/Tapes, 5 LUTs, 7 Blends)
        public String pinStyle = "pushpin";
        public int accentColor = 0xFFE53935;
        public int cardColor = 0;
        public String badgeText = "";
        public int badgeColor = 0xFFE5383B;
        public String lut = "none"; // none, noir, sepia, cold, cctv
        public float brightness = 1.0f;
        public float contrast = 1.0f;
        public float saturation = 1.0f;
        public float blur = 0f;
        public float glowBlur = 0f;
        public int glowColor = 0xFF4CC2FF;
        public String blendMode = "normal"; // normal, screen, multiply, overlay, lighter

        // Media & Specialized Element Fields
        public String mediaUri = "";
        public boolean mediaIsVideo = false;
        public float mediaTrimStart = 0f;
        public float mediaTrimEnd = 0f; // 0 = full source duration
        public float mediaSourceDur = 0f;
        public String imgFit = "cover"; // contain, cover, fill
        public float videoVolume = 1f;
        public boolean videoMuted = false;
        public boolean videoLoop = true;

        // Dossier / Marker / 3D Shape / Text / Connector Properties
        public boolean redacted = false;
        public int highlightLine = -1;
        public String markerShape = "circle"; // circle, underline, arrow, cross... (21)
        public float markerBend = 0f;
        public boolean markerPenTip = false;
        public String shape3dType = "cube";
        public String shape3dStyle = "solidWire";
        public boolean shape3dWireframe = true;
        public float spinX = 0.35f;
        public float spinY = 0.65f;
        public float spinZ = 0f;

        public String textPreset = "netflix";
        public String textAnim = "none";
        public String textFont = "sans"; // sans, serif, mono
        public String textAlign = "center"; // left, center, right
        public float textSize = 32f;
        public float textLineHeight = 1.2f;
        public float textTracking = 0f;
        public boolean textUppercase = false;
        public int textColor = 0; // 0 = auto based on preset
        public boolean textBgEnabled = true;
        public int textBgColor = 0xD80D111A;
        public float textStrokeWidth = 0f;
        public int textStrokeColor = 0xFF000000;
        public float textGlow = 0f;
        public int textGlowColor = 0xFF4CC2FF;
        public float textSpeed = 1.0f;

        public String connectorStyle = "arrow";
        public String connLabel = "";
        public float connWidth = 5.0f;
        public float connSag = 0f;
        public boolean connShowPins = true;
        public boolean connPulse = true;
        public boolean showMotionPath = false;

        // Detective Board Studio PRO 3D V5/V6/V7 Dedicated Fields (100% Parity!)
        public String odoStyle = "mechanical"; // 7 styles
        public float odoStart = 0f, odoEnd = 2026f, odoDur = 2.0f;
        public int odoDigits = 4;
        public String odoPrefix = "", odoSuffix = "";
        public boolean odoComma = true;

        public String railStyle = "ticked"; // arrow, ticked, dashed, doubleTrack
        public int railTicks = 6;
        public float railWidth = 4f;

        public String doodleKind = "eye"; // 15 doodle props
        public String phantomKind = "crown"; // 4 museum phantoms
        public boolean caseSpotlight = true;
        public float caseDissolve = 0f;
        public float caseLedStart = 0f, caseLedEnd = 100f;
        public String infoKind = "clockDial"; // 4 editorial info cards
        public float infoVal = 84f;
        public String infoSymbol = "";
        public String sketchStyle = "dryBrush"; // 5 sketch brushes
        public boolean sketchAutoArrow = false;
        public final List<Float> sketchPoints = new ArrayList<>();
        public String dnaMode = "splitBranch"; // 4 DNA/molecular clock modes
        public String dnaLabelA = "SPECIES A", dnaLabelB = "SPECIES B";
        public String hudKind = "hudReticle"; // 6 HUD callouts
        public String waveKind = "geneticWave"; // 4 data wave charts
        public String journalKind = "openJournal"; // 3 research/journal/tablet cards
        public String frameStyle = "default"; // 7 media frame styles
        public float frameBorderW = 11f;
        public String topLabel = "";
        public int topLabelBg = 0xFF18181B;
        public String textDeco = "none"; // 6 text decorations
        public int textDecoColor = 0xFFFDE047;
        public float markerWidth = 6.5f;
        public String coords = "";

        public String trackLaneId = "";
        public int layerOrder = 0;
        public boolean visible = true;
        public boolean locked = false;
        public String groupId = "";
        public final List<ElementKeyframe> keyframes = new ArrayList<>();

        public void upsertKeyframe(float t) {
            upsertKeyframe(t, "easeInOutCubic");
        }

        public void upsertKeyframe(float t, String easing) {
            for (ElementKeyframe k : keyframes) {
                if (Math.abs(k.timeSec - t) < 0.12f) {
                    k.x = x; k.y = y; k.z = z; k.rotation = rotation; k.scale = scale; k.opacity = opacity;
                    k.tiltX = tiltX; k.tiltY = tiltY;
                    if (easing != null && !easing.isEmpty()) k.easing = easing;
                    return;
                }
            }
            ElementKeyframe nk = new ElementKeyframe();
            nk.timeSec = t; nk.x = x; nk.y = y; nk.z = z; nk.rotation = rotation; nk.scale = scale; nk.opacity = opacity;
            nk.tiltX = tiltX; nk.tiltY = tiltY;
            nk.easing = (easing == null || easing.isEmpty()) ? "easeInOutCubic" : easing;
            keyframes.add(nk);
            Collections.sort(keyframes, Comparator.comparingDouble(k -> k.timeSec));
        }

        public float[] evaluateTransform(float t) {
            return MotionEngine.evaluateElementPose(this, t);
        }

        public BoardElement copy() {
            BoardElement b = new BoardElement();
            b.id = "el_" + UUID.randomUUID().toString().substring(0, 8);
            b.type = type; b.title = title; b.body = body; b.subtitle = subtitle;
            b.x = x; b.y = y; b.z = z;
            b.width = width; b.height = height; b.rotation = rotation;
            b.tiltX = tiltX; b.tiltY = tiltY; b.scale = scale; b.skewX = skewX; b.opacity = opacity;
            b.startSec = startSec; b.endSec = endSec;
            b.inAnim = inAnim; b.inEase = inEase; b.outAnim = outAnim; b.animDur = animDur; b.exitDur = exitDur;
            b.loopAnim = loopAnim; b.loopSpeed = loopSpeed; b.loopIntensity = loopIntensity;
            b.pinStyle = pinStyle; b.accentColor = accentColor; b.cardColor = cardColor;
            b.badgeText = badgeText; b.badgeColor = badgeColor;
            b.lut = lut; b.brightness = brightness; b.contrast = contrast; b.saturation = saturation;
            b.blur = blur; b.glowBlur = glowBlur; b.glowColor = glowColor; b.blendMode = blendMode;
            b.mediaUri = mediaUri; b.mediaIsVideo = mediaIsVideo;
            b.mediaTrimStart = mediaTrimStart; b.mediaTrimEnd = mediaTrimEnd; b.mediaSourceDur = mediaSourceDur;
            b.imgFit = imgFit; b.videoVolume = videoVolume; b.videoMuted = videoMuted; b.videoLoop = videoLoop;
            b.redacted = redacted; b.highlightLine = highlightLine;
            b.markerShape = markerShape; b.markerBend = markerBend; b.markerPenTip = markerPenTip;
            b.shape3dType = shape3dType; b.shape3dStyle = shape3dStyle; b.shape3dWireframe = shape3dWireframe;
            b.spinX = spinX; b.spinY = spinY; b.spinZ = spinZ;
            b.textPreset = textPreset; b.textAnim = textAnim; b.textFont = textFont; b.textAlign = textAlign;
            b.textSize = textSize; b.textLineHeight = textLineHeight; b.textTracking = textTracking; b.textUppercase = textUppercase;
            b.textColor = textColor; b.textBgEnabled = textBgEnabled; b.textBgColor = textBgColor;
            b.textStrokeWidth = textStrokeWidth; b.textStrokeColor = textStrokeColor;
            b.textGlow = textGlow; b.textGlowColor = textGlowColor; b.textSpeed = textSpeed;
            b.connectorStyle = connectorStyle; b.connLabel = connLabel; b.connWidth = connWidth;
            b.connSag = connSag; b.connShowPins = connShowPins; b.connPulse = connPulse;
            b.showMotionPath = showMotionPath;
            b.odoStyle = odoStyle; b.odoStart = odoStart; b.odoEnd = odoEnd; b.odoDur = odoDur; b.odoDigits = odoDigits; b.odoPrefix = odoPrefix; b.odoSuffix = odoSuffix; b.odoComma = odoComma;
            b.railStyle = railStyle; b.railTicks = railTicks; b.railWidth = railWidth;
            b.doodleKind = doodleKind; b.phantomKind = phantomKind;
            b.caseSpotlight = caseSpotlight; b.caseDissolve = caseDissolve; b.caseLedStart = caseLedStart; b.caseLedEnd = caseLedEnd;
            b.infoKind = infoKind; b.infoVal = infoVal; b.infoSymbol = infoSymbol;
            b.sketchStyle = sketchStyle; b.sketchAutoArrow = sketchAutoArrow; b.sketchPoints.addAll(sketchPoints);
            b.dnaMode = dnaMode; b.dnaLabelA = dnaLabelA; b.dnaLabelB = dnaLabelB;
            b.hudKind = hudKind; b.waveKind = waveKind; b.journalKind = journalKind;
            b.frameStyle = frameStyle; b.frameBorderW = frameBorderW; b.topLabel = topLabel; b.topLabelBg = topLabelBg;
            b.textDeco = textDeco; b.textDecoColor = textDecoColor; b.markerWidth = markerWidth; b.coords = coords;
            b.trackLaneId = trackLaneId; b.layerOrder = layerOrder;
            b.visible = visible; b.locked = locked; b.groupId = groupId;
            for (ElementKeyframe kf : keyframes) {
                ElementKeyframe nk = new ElementKeyframe();
                nk.timeSec = kf.timeSec; nk.x = kf.x; nk.y = kf.y; nk.z = kf.z;
                nk.rotation = kf.rotation; nk.scale = kf.scale; nk.opacity = kf.opacity;
                nk.tiltX = kf.tiltX; nk.tiltY = kf.tiltY; nk.easing = kf.easing;
                b.keyframes.add(nk);
            }
            return b;
        }

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id); o.put("type", type); o.put("title", title); o.put("body", body); o.put("subtitle", subtitle);
            o.put("x", x); o.put("y", y); o.put("z", z);
            o.put("width", width); o.put("height", height); o.put("rotation", rotation);
            o.put("tiltX", tiltX); o.put("tiltY", tiltY); o.put("scale", scale); o.put("skewX", skewX); o.put("opacity", opacity);
            o.put("startSec", startSec); o.put("endSec", endSec);
            o.put("inAnim", inAnim); o.put("inEase", inEase); o.put("outAnim", outAnim); o.put("animDur", animDur); o.put("exitDur", exitDur);
            o.put("loopAnim", loopAnim); o.put("loopSpeed", loopSpeed); o.put("loopIntensity", loopIntensity);
            o.put("pinStyle", pinStyle); o.put("accentColor", accentColor); o.put("cardColor", cardColor);
            o.put("badgeText", badgeText); o.put("badgeColor", badgeColor);
            o.put("lut", lut); o.put("brightness", brightness); o.put("contrast", contrast); o.put("saturation", saturation);
            o.put("blur", blur); o.put("glowBlur", glowBlur); o.put("glowColor", glowColor); o.put("blendMode", blendMode);
            o.put("mediaUri", mediaUri); o.put("mediaIsVideo", mediaIsVideo);
            o.put("mediaTrimStart", mediaTrimStart); o.put("mediaTrimEnd", mediaTrimEnd); o.put("mediaSourceDur", mediaSourceDur);
            o.put("imgFit", imgFit); o.put("videoVolume", videoVolume); o.put("videoMuted", videoMuted); o.put("videoLoop", videoLoop);
            o.put("redacted", redacted); o.put("highlightLine", highlightLine);
            o.put("markerShape", markerShape); o.put("markerBend", markerBend); o.put("markerPenTip", markerPenTip);
            o.put("shape3dType", shape3dType); o.put("shape3dStyle", shape3dStyle); o.put("shape3dWireframe", shape3dWireframe);
            o.put("spinX", spinX); o.put("spinY", spinY); o.put("spinZ", spinZ);
            o.put("textPreset", textPreset); o.put("textAnim", textAnim); o.put("textFont", textFont); o.put("textAlign", textAlign);
            o.put("textSize", textSize); o.put("textLineHeight", textLineHeight); o.put("textTracking", textTracking); o.put("textUppercase", textUppercase);
            o.put("textColor", textColor); o.put("textBgEnabled", textBgEnabled); o.put("textBgColor", textBgColor);
            o.put("textStrokeWidth", textStrokeWidth); o.put("textStrokeColor", textStrokeColor);
            o.put("textGlow", textGlow); o.put("textGlowColor", textGlowColor); o.put("textSpeed", textSpeed);
            o.put("connectorStyle", connectorStyle); o.put("connLabel", connLabel); o.put("connWidth", connWidth);
            o.put("connSag", connSag); o.put("connShowPins", connShowPins); o.put("connPulse", connPulse);
            o.put("showMotionPath", showMotionPath);
            o.put("odoStyle", odoStyle); o.put("odoStart", odoStart); o.put("odoEnd", odoEnd); o.put("odoDur", odoDur); o.put("odoDigits", odoDigits); o.put("odoPrefix", odoPrefix); o.put("odoSuffix", odoSuffix); o.put("odoComma", odoComma);
            o.put("railStyle", railStyle); o.put("railTicks", railTicks); o.put("railWidth", railWidth);
            o.put("doodleKind", doodleKind); o.put("phantomKind", phantomKind);
            o.put("caseSpotlight", caseSpotlight); o.put("caseDissolve", caseDissolve); o.put("caseLedStart", caseLedStart); o.put("caseLedEnd", caseLedEnd);
            o.put("infoKind", infoKind); o.put("infoVal", infoVal); o.put("infoSymbol", infoSymbol);
            o.put("sketchStyle", sketchStyle); o.put("sketchAutoArrow", sketchAutoArrow);
            JSONArray sp = new JSONArray(); for (Float f : sketchPoints) sp.put(f); o.put("sketchPoints", sp);
            o.put("dnaMode", dnaMode); o.put("dnaLabelA", dnaLabelA); o.put("dnaLabelB", dnaLabelB);
            o.put("hudKind", hudKind); o.put("waveKind", waveKind); o.put("journalKind", journalKind);
            o.put("frameStyle", frameStyle); o.put("frameBorderW", frameBorderW);
            o.put("topLabel", topLabel); o.put("topLabelBg", topLabelBg);
            o.put("textDeco", textDeco); o.put("textDecoColor", textDecoColor); o.put("markerWidth", markerWidth); o.put("coords", coords);
            o.put("trackLaneId", trackLaneId); o.put("layerOrder", layerOrder);
            o.put("visible", visible); o.put("locked", locked); o.put("groupId", groupId);
            JSONArray kfs = new JSONArray();
            for (ElementKeyframe k : keyframes) kfs.put(k.toJson());
            o.put("keyframes", kfs);
            return o;
        }

        public static BoardElement fromJson(JSONObject o) {
            BoardElement e = new BoardElement();
            e.id = o.optString("id", e.id);
            e.type = o.optString("type", "sticky");
            e.title = o.optString("title", "NOTE");
            e.body = o.optString("body", "");
            e.subtitle = o.optString("subtitle", "");
            e.x = (float) o.optDouble("x", 0);
            e.y = (float) o.optDouble("y", 0);
            e.z = (float) o.optDouble("z", 0);
            e.width = (float) o.optDouble("width", 280);
            e.height = (float) o.optDouble("height", 220);
            e.rotation = (float) o.optDouble("rotation", 0);
            e.tiltX = (float) o.optDouble("tiltX", 0);
            e.tiltY = (float) o.optDouble("tiltY", 0);
            e.scale = (float) o.optDouble("scale", 1.0);
            e.skewX = (float) o.optDouble("skewX", 0.0);
            e.opacity = (float) o.optDouble("opacity", 1.0);
            e.startSec = (float) o.optDouble("startSec", 0);
            e.endSec = (float) o.optDouble("endSec", 12);
            e.inAnim = o.optString("inAnim", "pop");
            e.inEase = o.optString("inEase", "easeOutExpo");
            e.outAnim = o.optString("outAnim", "none");
            e.animDur = (float) o.optDouble("animDur", 0.45);
            e.exitDur = (float) o.optDouble("exitDur", 0.40);
            e.loopAnim = o.optString("loopAnim", "none");
            e.loopSpeed = (float) o.optDouble("loopSpeed", 1.0);
            e.loopIntensity = (float) o.optDouble("loopIntensity", 1.0);
            e.pinStyle = o.optString("pinStyle", "pushpin");
            e.accentColor = o.optInt("accentColor", 0xFFE53935);
            e.cardColor = o.optInt("cardColor", 0);
            e.badgeText = o.optString("badgeText", "");
            e.badgeColor = o.optInt("badgeColor", 0xFFE5383B);
            e.lut = o.optString("lut", "none");
            e.brightness = (float) o.optDouble("brightness", 1.0);
            e.contrast = (float) o.optDouble("contrast", 1.0);
            e.saturation = (float) o.optDouble("saturation", 1.0);
            e.blur = (float) o.optDouble("blur", 0.0);
            e.glowBlur = (float) o.optDouble("glowBlur", 0.0);
            e.glowColor = o.optInt("glowColor", 0xFF4CC2FF);
            e.blendMode = o.optString("blendMode", "normal");
            e.mediaUri = o.optString("mediaUri", "");
            e.mediaIsVideo = o.optBoolean("mediaIsVideo", "video".equals(e.type));
            e.mediaTrimStart = (float) o.optDouble("mediaTrimStart", 0);
            e.mediaTrimEnd = (float) o.optDouble("mediaTrimEnd", 0);
            e.mediaSourceDur = (float) o.optDouble("mediaSourceDur", 0);
            e.imgFit = o.optString("imgFit", "cover");
            e.videoVolume = (float) o.optDouble("videoVolume", 1.0);
            e.videoMuted = o.optBoolean("videoMuted", false);
            e.videoLoop = o.optBoolean("videoLoop", true);
            e.redacted = o.optBoolean("redacted", false);
            e.highlightLine = o.optInt("highlightLine", -1);
            e.markerShape = o.optString("markerShape", "circle");
            e.markerBend = (float) o.optDouble("markerBend", 0.0);
            e.markerPenTip = o.optBoolean("markerPenTip", false);
            e.shape3dType = o.optString("shape3dType", "cube");
            e.shape3dStyle = o.optString("shape3dStyle", "solidWire");
            e.shape3dWireframe = o.optBoolean("shape3dWireframe", true);
            e.spinX = (float) o.optDouble("spinX", 0.35);
            e.spinY = (float) o.optDouble("spinY", 0.65);
            e.spinZ = (float) o.optDouble("spinZ", 0.0);
            e.textPreset = o.optString("textPreset", "netflix");
            e.textAnim = o.optString("textAnim", "none");
            e.textFont = o.optString("textFont", "sans");
            e.textAlign = o.optString("textAlign", "center");
            e.textSize = (float) o.optDouble("textSize", 32.0);
            e.textLineHeight = (float) o.optDouble("textLineHeight", 1.2);
            e.textTracking = (float) o.optDouble("textTracking", 0.0);
            e.textUppercase = o.optBoolean("textUppercase", false);
            e.textColor = o.optInt("textColor", 0);
            e.textBgEnabled = o.optBoolean("textBgEnabled", true);
            e.textBgColor = o.optInt("textBgColor", 0xD80D111A);
            e.textStrokeWidth = (float) o.optDouble("textStrokeWidth", 0.0);
            e.textStrokeColor = o.optInt("textStrokeColor", 0xFF000000);
            e.textGlow = (float) o.optDouble("textGlow", 0.0);
            e.textGlowColor = o.optInt("textGlowColor", 0xFF4CC2FF);
            e.textSpeed = (float) o.optDouble("textSpeed", 1.0);
            e.connectorStyle = o.optString("connectorStyle", "arrow");
            e.connLabel = o.optString("connLabel", "");
            e.connWidth = (float) o.optDouble("connWidth", 5.0);
            e.connSag = (float) o.optDouble("connSag", 0.0);
            e.connShowPins = o.optBoolean("connShowPins", true);
            e.connPulse = o.optBoolean("connPulse", true);
            e.showMotionPath = o.optBoolean("showMotionPath", false);
            e.odoStyle = o.optString("odoStyle", "mechanical");
            e.odoStart = (float) o.optDouble("odoStart", 0); e.odoEnd = (float) o.optDouble("odoEnd", 2026);
            e.odoDur = (float) o.optDouble("odoDur", 2.0); e.odoDigits = o.optInt("odoDigits", 4);
            e.odoPrefix = o.optString("odoPrefix", ""); e.odoSuffix = o.optString("odoSuffix", ""); e.odoComma = o.optBoolean("odoComma", true);
            e.railStyle = o.optString("railStyle", "ticked"); e.railTicks = o.optInt("railTicks", 6); e.railWidth = (float) o.optDouble("railWidth", 4.0);
            e.doodleKind = o.optString("doodleKind", "eye"); e.phantomKind = o.optString("phantomKind", "crown");
            e.caseSpotlight = o.optBoolean("caseSpotlight", true); e.caseDissolve = (float) o.optDouble("caseDissolve", 0.0);
            e.caseLedStart = (float) o.optDouble("caseLedStart", 0.0); e.caseLedEnd = (float) o.optDouble("caseLedEnd", 100.0);
            e.infoKind = o.optString("infoKind", "clockDial"); e.infoVal = (float) o.optDouble("infoVal", 84.0); e.infoSymbol = o.optString("infoSymbol", "");
            e.sketchStyle = o.optString("sketchStyle", "dryBrush"); e.sketchAutoArrow = o.optBoolean("sketchAutoArrow", false);
            JSONArray sp = o.optJSONArray("sketchPoints"); if (sp != null) for (int i = 0; i < sp.length(); i++) e.sketchPoints.add((float) sp.optDouble(i, 0));
            e.dnaMode = o.optString("dnaMode", "splitBranch"); e.dnaLabelA = o.optString("dnaLabelA", "SPECIES A"); e.dnaLabelB = o.optString("dnaLabelB", "SPECIES B");
            e.hudKind = o.optString("hudKind", "hudReticle"); e.waveKind = o.optString("waveKind", "geneticWave"); e.journalKind = o.optString("journalKind", "openJournal");
            e.frameStyle = o.optString("frameStyle", "default"); e.frameBorderW = (float) o.optDouble("frameBorderW", 11.0);
            e.topLabel = o.optString("topLabel", ""); e.topLabelBg = o.optInt("topLabelBg", 0xFF18181B);
            e.textDeco = o.optString("textDeco", "none"); e.textDecoColor = o.optInt("textDecoColor", 0xFFFDE047);
            e.markerWidth = (float) o.optDouble("markerWidth", 6.5); e.coords = o.optString("coords", "");
            e.trackLaneId = o.optString("trackLaneId", e.id);
            e.layerOrder = o.optInt("layerOrder", 0);
            e.visible = o.optBoolean("visible", true);
            e.locked = o.optBoolean("locked", false);
            e.groupId = o.optString("groupId", "");
            JSONArray kfs = o.optJSONArray("keyframes");
            if (kfs != null) {
                for (int i = 0; i < kfs.length(); i++) {
                    JSONObject ko = kfs.optJSONObject(i);
                    if (ko != null) e.keyframes.add(ElementKeyframe.fromJson(ko));
                }
            }
            return e;
        }
    }

    public static class YarnConnection {
        public String id = "yn_" + UUID.randomUUID().toString().substring(0, 8);
        public String fromId = "";
        public String toId = "";
        public String label = "";
        public int color = 0xFFE53935;
        public boolean dashed = false;
        // 12 styles: yarn, arrow, doubleArrow, dashed, dashedArrow, dotted, neon, neonArrow, doubleLine, handDrawn, lightning, chain
        public String style = "yarn";
        public float width = 4.2f;
        public float sag = 42f;
        public boolean pulse = false;
        public boolean showPins = true;

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id); o.put("fromId", fromId); o.put("toId", toId);
            o.put("label", label); o.put("color", color); o.put("dashed", dashed);
            o.put("style", style); o.put("width", width); o.put("sag", sag);
            o.put("pulse", pulse); o.put("showPins", showPins);
            return o;
        }

        public static YarnConnection fromJson(JSONObject o) {
            YarnConnection c = new YarnConnection();
            c.id = o.optString("id", c.id);
            c.fromId = o.optString("fromId", "");
            c.toId = o.optString("toId", "");
            c.label = o.optString("label", "");
            c.color = o.optInt("color", 0xFFE53935);
            c.dashed = o.optBoolean("dashed", false);
            c.style = o.optString("style", c.dashed ? "dashed" : "yarn");
            c.width = (float) o.optDouble("width", 4.2);
            c.sag = (float) o.optDouble("sag", 42.0);
            c.pulse = o.optBoolean("pulse", false);
            c.showPins = o.optBoolean("showPins", true);
            return c;
        }
    }

    public static class Project {
        public String id = "proj_" + System.currentTimeMillis();
        public String title = "Harbour Syndicate";
        public String aspect = "16:9"; // 16:9, 9:16, 1:1, 21:9, 4:5
        public int resolution = 1080;
        public int fps = 30;
        public float durationSec = 14f;
        public boolean is3D = true;
        public String boardStyle = "cork"; // ALL 31 surfaces!
        public float vignetteStrength = 0.72f;
        public float gridOpacity = 0.25f;
        public boolean show3DGrid = false;
        public boolean filmGrain = true;
        public float filmGrainStrength = 0.14f;
        public float spotX = 0.50f;
        public float spotY = 0.44f;
        public float spotRadius = 0.65f;
        public float spotIntensity = 0.35f;
        public String colorGrade = "none"; // none, noir, tealOrange, coldCrime, vintage70s, cyber, highContrastBW, bleachBypass
        public String letterbox = "0"; // 0, 2.39, 2, 1.85
        public String particleType = "dust"; // dust, rain, embers, ash, matrix
        public float particleDensity = 0f;
        public float lightLeak = 0f;
        public float chromaticAberration = 0f;
        public float scanlines = 0f;
        public float shadowDepth = 0.65f;
        public boolean cctvHud = false;
        public float sunShadowStrength = 0f;
        public float sunShadowAngle = -28f;
        public float speedLinesStrength = 0f;
        public int speedLinesColor = 0xFFFFFFFF;
        public boolean whiteboardFrame = false;
        public int lineBoilFps = 0; // 0=Off, 12=Vox Boil, 8=Stop-Motion
        public String cameraShake = "subtle"; // none, subtle, handheld
        public float handheldStrength = 0.25f; // 0..1 continuous handheld micro-drift (#c_hh)
        public float dofStrength = 0f; // 0..1 rack-focus depth of field (#c_dof)
        public float motionBlurStrength = 0.45f; // 0..1 whip-pan motion blur (#c_mblur)
        public boolean lock2D = false; // 2D Lock (#i_unlock2d)
        public boolean snapToGrid = false; // Board Snap (#b_snap)
        public int zoomRangeMode = 2; // 0=Normal (0.1-5x), 1=Deep (0.02-50x), 2=Infinite (0.001-10000x)
        public float sfxVolume = 0.85f;
        public CameraState baseCamera = new CameraState();
        public long createdAt = System.currentTimeMillis();
        public long updatedAt = System.currentTimeMillis();

        public final List<BoardElement> elements = new ArrayList<>();
        public final List<YarnConnection> connections = new ArrayList<>();
        public final List<CameraKeyframe> cameraKeyframes = new ArrayList<>();
        public final List<AudioClip> audioClips = new ArrayList<>();
        public final List<TimelineMarker> markers = new ArrayList<>();

        public int[] getExportDimensions(int resHeight) {
            if ("9:16".equals(aspect)) {
                int w = Math.round(resHeight * 9f / 16f / 2f) * 2;
                return new int[]{w, resHeight};
            } else if ("21:9".equals(aspect)) {
                int w = Math.round(resHeight * 21f / 9f / 2f) * 2;
                return new int[]{w, resHeight};
            } else if ("4:5".equals(aspect)) {
                int w = Math.round(resHeight * 4f / 5f / 2f) * 2;
                return new int[]{w, resHeight};
            } else if ("1:1".equals(aspect)) {
                return new int[]{resHeight, resHeight};
            } else {
                int w = Math.round(resHeight * 16f / 9f / 2f) * 2;
                return new int[]{w, resHeight};
            }
        }

        public float getAspectFloat() {
            if ("9:16".equals(aspect)) return 9f / 16f;
            if ("21:9".equals(aspect)) return 21f / 9f;
            if ("4:5".equals(aspect)) return 4f / 5f;
            if ("1:1".equals(aspect)) return 1f;
            return 16f / 9f;
        }

        public CameraState evaluateCamera(float t) {
            return evaluateCamera(t, true);
        }

        public CameraState evaluateCamera(float t, boolean includeHandheld) {
            CameraState c;
            if (cameraKeyframes.isEmpty()) {
                c = baseCamera != null ? baseCamera.copy() : new CameraState();
            } else {
                List<CameraKeyframe> kfs = cameraKeyframes;
                boolean sorted = true;
                for (int i = 1; i < kfs.size(); i++) {
                    if (kfs.get(i).timeSec < kfs.get(i - 1).timeSec) { sorted = false; break; }
                }
                if (!sorted) {
                    kfs = new ArrayList<>(cameraKeyframes);
                    Collections.sort(kfs, Comparator.comparingDouble(k -> k.timeSec));
                }
                if (t <= kfs.get(0).timeSec) {
                    c = kfs.get(0).copy();
                } else {
                    CameraKeyframe last = kfs.get(kfs.size() - 1);
                    if (t >= last.timeSec) {
                        c = last.copy();
                    } else {
                        c = last.copy();
                        for (int i = 0; i < kfs.size() - 1; i++) {
                            CameraKeyframe a = kfs.get(i);
                            CameraKeyframe b = kfs.get(i + 1);
                            if (t >= a.timeSec && t <= b.timeSec) {
                                float u = (t - a.timeSec) / Math.max(0.0001f, b.timeSec - a.timeSec);
                                float e = MotionEngine.ease(b.easing, u);
                                c = new CameraState();
                                c.posX = a.posX + (b.posX - a.posX) * e;
                                c.posY = a.posY + (b.posY - a.posY) * e;
                                c.depthZ = a.depthZ + (b.depthZ - a.depthZ) * e;
                                // Exponential interpolation for zoom so infinite-zoom transitions feel uniform!
                                float za = Math.max(0.0005f, a.zoom), zb = Math.max(0.0005f, b.zoom);
                                if (Math.max(za / zb, zb / za) > 2.2f) {
                                    double logZ = Math.log(za) + (Math.log(zb) - Math.log(za)) * e;
                                    c.zoom = (float) Math.exp(Math.max(-8.0, Math.min(12.0, logZ)));
                                } else {
                                    c.zoom = a.zoom + (b.zoom - a.zoom) * e;
                                }
                                c.zoom = Math.max(0.0005f, Math.min(100000f, c.zoom));
                                c.spinZ = a.spinZ + (b.spinZ - a.spinZ) * e;
                                c.yawY = a.yawY + (b.yawY - a.yawY) * e;
                                c.pitchX = a.pitchX + (b.pitchX - a.pitchX) * e;
                                c.fov = Math.max(10f, Math.min(150f, a.fov + (b.fov - a.fov) * e));
                                c.dof = Math.max(0f, Math.min(1f, a.dof + (b.dof - a.dof) * e));
                                c.nearBlur = Math.max(0f, a.nearBlur + (b.nearBlur - a.nearBlur) * e);
                                c.focusRange = Math.max(10f, a.focusRange + (b.focusRange - a.focusRange) * e);
                                c.fadeRange = Math.max(0f, a.fadeRange + (b.fadeRange - a.fadeRange) * e);
                                break;
                            }
                        }
                    }
                }
            }
            if (includeHandheld) {
                float hh = handheldStrength;
                if (hh <= 0.001f && ("subtle".equals(cameraShake) || "handheld".equals(cameraShake))) {
                    hh = "handheld".equals(cameraShake) ? 0.75f : 0.25f;
                }
                if (hh > 0.005f && !"none".equals(cameraShake)) {
                    float amp = hh * 8.0f / Math.max(0.0005f, c.zoom);
                    c.posX += (float) (Math.sin(t * 2.1f) * amp + Math.sin(t * 0.83f) * amp * 0.45f);
                    c.posY += (float) (Math.cos(t * 1.7f) * amp * 0.7f + Math.cos(t * 0.61f) * amp * 0.35f);
                    c.spinZ += (float) Math.sin(t * 1.3f) * (hh * 0.55f);
                }
            }
            return c;
        }

        public void upsertCameraKeyframe(float timeSec, CameraState state) {
            upsertCameraKeyframe(timeSec, state, "easeInOutCubic");
        }

        public void upsertCameraKeyframe(float timeSec, CameraState state, String easing) {
            for (CameraKeyframe k : cameraKeyframes) {
                if (Math.abs(k.timeSec - timeSec) < 0.12f) {
                    k.posX = state.posX; k.posY = state.posY; k.depthZ = state.depthZ;
                    k.zoom = state.zoom; k.spinZ = state.spinZ; k.yawY = state.yawY; k.pitchX = state.pitchX;
                    k.fov = state.fov; k.dof = state.dof;
                    k.nearBlur = state.nearBlur; k.focusRange = state.focusRange; k.fadeRange = state.fadeRange;
                    if (easing != null && !easing.isEmpty()) k.easing = easing;
                    return;
                }
            }
            CameraKeyframe nk = new CameraKeyframe();
            nk.timeSec = timeSec;
            nk.easing = (easing == null || easing.isEmpty()) ? "easeInOutCubic" : easing;
            nk.posX = state.posX; nk.posY = state.posY; nk.depthZ = state.depthZ;
            nk.zoom = state.zoom; nk.spinZ = state.spinZ; nk.yawY = state.yawY; nk.pitchX = state.pitchX;
            nk.fov = state.fov; nk.dof = state.dof;
            nk.nearBlur = state.nearBlur; nk.focusRange = state.focusRange; nk.fadeRange = state.fadeRange;
            cameraKeyframes.add(nk);
            Collections.sort(cameraKeyframes, Comparator.comparingDouble(k -> k.timeSec));
        }

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id); o.put("title", title); o.put("aspect", aspect);
            o.put("resolution", resolution); o.put("fps", fps); o.put("durationSec", durationSec);
            o.put("is3D", is3D); o.put("boardStyle", boardStyle);
            o.put("vignetteStrength", vignetteStrength); o.put("gridOpacity", gridOpacity);
            o.put("show3DGrid", show3DGrid); o.put("filmGrain", filmGrain); o.put("filmGrainStrength", filmGrainStrength);
            o.put("spotX", spotX); o.put("spotY", spotY); o.put("spotRadius", spotRadius); o.put("spotIntensity", spotIntensity);
            o.put("colorGrade", colorGrade); o.put("letterbox", letterbox);
            o.put("particleType", particleType); o.put("particleDensity", particleDensity);
            o.put("lightLeak", lightLeak); o.put("chromaticAberration", chromaticAberration);
            o.put("scanlines", scanlines); o.put("shadowDepth", shadowDepth); o.put("cctvHud", cctvHud);
            o.put("sunShadowStrength", sunShadowStrength); o.put("sunShadowAngle", sunShadowAngle);
            o.put("speedLinesStrength", speedLinesStrength); o.put("speedLinesColor", speedLinesColor);
            o.put("whiteboardFrame", whiteboardFrame); o.put("lineBoilFps", lineBoilFps);
            o.put("cameraShake", cameraShake); o.put("handheldStrength", handheldStrength);
            o.put("dofStrength", dofStrength); o.put("motionBlurStrength", motionBlurStrength);
            o.put("lock2D", lock2D); o.put("snapToGrid", snapToGrid); o.put("zoomRangeMode", zoomRangeMode);
            o.put("sfxVolume", sfxVolume);
            if (baseCamera != null) {
                CameraKeyframe bc = new CameraKeyframe();
                bc.posX = baseCamera.posX; bc.posY = baseCamera.posY; bc.depthZ = baseCamera.depthZ;
                bc.zoom = baseCamera.zoom; bc.spinZ = baseCamera.spinZ; bc.yawY = baseCamera.yawY;
                bc.pitchX = baseCamera.pitchX; bc.fov = baseCamera.fov; bc.dof = baseCamera.dof;
                bc.nearBlur = baseCamera.nearBlur; bc.focusRange = baseCamera.focusRange; bc.fadeRange = baseCamera.fadeRange;
                o.put("baseCamera", bc.toJson());
            }
            o.put("createdAt", createdAt); o.put("updatedAt", System.currentTimeMillis());

            JSONArray els = new JSONArray();
            for (BoardElement e : elements) els.put(e.toJson());
            o.put("elements", els);

            JSONArray conns = new JSONArray();
            for (YarnConnection c : connections) conns.put(c.toJson());
            o.put("connections", conns);

            JSONArray kfs = new JSONArray();
            for (CameraKeyframe k : cameraKeyframes) kfs.put(k.toJson());
            o.put("cameraKeyframes", kfs);

            JSONArray auds = new JSONArray();
            for (AudioClip a : audioClips) auds.put(a.toJson());
            o.put("audioClips", auds);

            JSONArray mks = new JSONArray();
            for (TimelineMarker m : markers) mks.put(m.toJson());
            o.put("markers", mks);
            return o;
        }

        public static Project fromJson(JSONObject o) {
            Project p = new Project();
            p.id = o.optString("id", p.id);
            p.title = o.optString("title", "Untitled Board");
            p.aspect = o.optString("aspect", "16:9");
            p.resolution = o.optInt("resolution", 1080);
            p.fps = o.optInt("fps", 30);
            p.durationSec = (float) o.optDouble("durationSec", 14.0);
            p.is3D = o.optBoolean("is3D", true);
            p.boardStyle = o.optString("boardStyle", "cork");
            p.vignetteStrength = (float) o.optDouble("vignetteStrength", 0.72);
            p.gridOpacity = (float) o.optDouble("gridOpacity", 0.25);
            p.show3DGrid = o.optBoolean("show3DGrid", false);
            p.filmGrain = o.optBoolean("filmGrain", true);
            p.filmGrainStrength = (float) o.optDouble("filmGrainStrength", 0.14);
            p.spotX = (float) o.optDouble("spotX", 0.50);
            p.spotY = (float) o.optDouble("spotY", 0.44);
            p.spotRadius = (float) o.optDouble("spotRadius", 0.65);
            p.spotIntensity = (float) o.optDouble("spotIntensity", 0.35);
            p.colorGrade = o.optString("colorGrade", "none");
            p.letterbox = o.optString("letterbox", "0");
            p.particleType = o.optString("particleType", "dust");
            p.particleDensity = (float) o.optDouble("particleDensity", 0.0);
            p.lightLeak = (float) o.optDouble("lightLeak", 0.0);
            p.chromaticAberration = (float) o.optDouble("chromaticAberration", 0.0);
            p.scanlines = (float) o.optDouble("scanlines", 0.0);
            p.shadowDepth = (float) o.optDouble("shadowDepth", 0.65);
            p.cctvHud = o.optBoolean("cctvHud", false);
            p.sunShadowStrength = (float) o.optDouble("sunShadowStrength", 0.0);
            p.sunShadowAngle = (float) o.optDouble("sunShadowAngle", -28.0);
            p.speedLinesStrength = (float) o.optDouble("speedLinesStrength", 0.0);
            p.speedLinesColor = o.optInt("speedLinesColor", 0xFFFFFFFF);
            p.whiteboardFrame = o.optBoolean("whiteboardFrame", false);
            p.lineBoilFps = o.optInt("lineBoilFps", 0);
            p.cameraShake = o.optString("cameraShake", "subtle");
            p.handheldStrength = (float) o.optDouble("handheldStrength", "none".equals(p.cameraShake) ? 0.0 : ("handheld".equals(p.cameraShake) ? 0.75 : 0.25));
            p.dofStrength = (float) o.optDouble("dofStrength", 0.0);
            p.motionBlurStrength = (float) o.optDouble("motionBlurStrength", 0.45);
            p.lock2D = o.optBoolean("lock2D", false);
            p.snapToGrid = o.optBoolean("snapToGrid", false);
            p.zoomRangeMode = o.optInt("zoomRangeMode", 2);
            p.sfxVolume = (float) o.optDouble("sfxVolume", 0.85);
            JSONObject bco = o.optJSONObject("baseCamera");
            if (bco != null) p.baseCamera = CameraKeyframe.fromJson(bco).copy();
            p.createdAt = o.optLong("createdAt", System.currentTimeMillis());
            p.updatedAt = o.optLong("updatedAt", System.currentTimeMillis());

            JSONArray els = o.optJSONArray("elements");
            if (els != null) for (int i = 0; i < els.length(); i++) { JSONObject eo = els.optJSONObject(i); if (eo != null) p.elements.add(BoardElement.fromJson(eo)); }
            JSONArray conns = o.optJSONArray("connections");
            if (conns != null) for (int i = 0; i < conns.length(); i++) { JSONObject co = conns.optJSONObject(i); if (co != null) p.connections.add(YarnConnection.fromJson(co)); }
            JSONArray kfs = o.optJSONArray("cameraKeyframes");
            if (kfs != null) for (int i = 0; i < kfs.length(); i++) { JSONObject ko = kfs.optJSONObject(i); if (ko != null) p.cameraKeyframes.add(CameraKeyframe.fromJson(ko)); }
            JSONArray auds = o.optJSONArray("audioClips");
            if (auds != null) for (int i = 0; i < auds.length(); i++) { JSONObject ao = auds.optJSONObject(i); if (ao != null) p.audioClips.add(AudioClip.fromJson(ao)); }
            JSONArray mks = o.optJSONArray("markers");
            if (mks != null) for (int i = 0; i < mks.length(); i++) { JSONObject mo = mks.optJSONObject(i); if (mo != null) p.markers.add(TimelineMarker.fromJson(mo)); }
            return p;
        }

        // =========================================================================
        // ALL 17+ WEB APP TEMPLATES (1:1 PARITY WITH studio.html & index.html!)
        // =========================================================================
        public static Project createTemplateByKey(String key) {
            if (key == null) return createHarbourSyndicateTemplate();
            switch (key) {
                case "truecrime":
                case "harbour": return createHarbourSyndicateTemplate();
                case "heist": return createThemedTemplate("Follow The Money", "blueprint", "16:9", "tealOrange", "arrow", 0xFF4CC2FF, "SHELL CORP #1", "OFFSHORE TRUST", "CAYMAN VAULT $42M", "cube");
                case "coldwar": return createThemedTemplate("Cold War Classified", "parchment", "16:9", "vintage70s", "dashed", 0xFFE5383B, "BERLIN STATION", "CIPHER KEY 1971", "EYES ONLY", "pushpin3d");
                case "editorial": return createEditorialExplainerTemplate("Documentary Essay (Vox)", "editorial");
                case "viral916": return createThemedTemplate("9:16 Viral Hook", "noir", "9:16", "noir", "neonArrow", 0xFFE5383B, "WAIT FOR IT...", "THE HIDDEN CLUE", "EXPOSED", "diamond");
                case "fraud": return createThemedTemplate("Tech Fraud & Leak", "noir", "16:9", "coldCrime", "neon", 0xFF38BDF8, "WHISTLEBLOWER", "INTERNAL MEMO", "$1.4B SHORTFALL", "briefcase3d");
                case "coldcase": return createThemedTemplate("Unsolved Cold Case", "chalkboard", "16:9", "bleachBypass", "yarn", 0xFFE5383B, "CASE #1989-B", "LAST KNOWN SIGNAL", "UNSOLVED", "magnifier3d");
                case "cyber": {
                    Project p = createThemedTemplate("Cyber Espionage Grid", "live_matrix", "16:9", "cyber", "neonArrow", 0xFF22C55E, "NODE 192.168.4.1", "ZERO-DAY PAYLOAD", "BREACH DETECTED", "icosahedron");
                    p.particleType = "matrix"; p.particleDensity = 0.55f; p.cctvHud = true; p.scanlines = 0.25f;
                    return p;
                }
                case "archive": return createThemedTemplate("1924 Historical Archive", "kraft", "16:9", "vintage70s", "doubleLine", 0xFFD97706, "ARCHIVE 1924", "EXPEDITION LOG", "DECLASSIFIED", "sphere");
                case "monopoly": return createThemedTemplate("Corporate Power Web", "felt", "16:9", "tealOrange", "doubleArrow", 0xFFE9A84C, "HOLDING GROUP", "BOARD OVERLAP", "94% MARKET SHARE", "hexPrism");
                case "showcase3d": {
                    Project p = createThemedTemplate("3D Master Showcase", "live_aurora", "16:9", "none", "neon", 0xFF4CC2FF, "DNA EVIDENCE", "3D ORBITAL INTEL", "KINEPLOT 3D", "dnaHelix3d");
                    p.durationSec = 10f; p.particleType = "dust"; p.particleDensity = 0.5f; p.show3DGrid = true;
                    return p;
                }
                case "trailer": {
                    Project p = createThemedTemplate("21:9 Cinema Trailer", "live_embers", "21:9", "tealOrange", "lightning", 0xFFE5383B, "CHAPTER ONE", "THE CONSPIRACY", "COMING SOON", "star3d");
                    p.durationSec = 15f; p.letterbox = "2.39"; p.particleType = "embers"; p.particleDensity = 0.6f; p.lightLeak = 0.35f;
                    return p;
                }
                case "birthday": return createBirthdayTemplate("Birthday Celebration 3D", "birthday", "16:9");
                case "bday_gold": return createBirthdayTemplate("Royal Black & Gold Birthday", "bday_gold", "16:9");
                case "bday_pastel": return createBirthdayTemplate("Pastel Dream Birthday", "bday_pastel", "16:9");
                case "bday_neon": return createBirthdayTemplate("Neon Night Party", "bday_neon", "9:16");
                case "bday_floral": return createBirthdayTemplate("Rose Gold Birthday Tribute", "bday_floral", "16:9");
                case "whiteboard": return createEditorialExplainerTemplate("Whiteboard Studio Lecture", "exp_whiteboard");
                case "chalkboard": return createEditorialExplainerTemplate("Classroom Chalkboard", "exp_chalkboard");
                case "voxAnimals": return createVoxV7Template("Vox Whiteboard Explainer", "whiteboardGrid", "odometer", "doodle", "timelineRail");
                case "voxTimeline": return createVoxV7Template("Vox Timeline & Panic Doc", "editorialPaper", "timelineRail", "odometer", "hudCallout");
                case "voxInvestigation": return createVoxV7Template("Vox Science Investigation", "whiteboardMath", "exhibitCase", "infoCard", "journalCard");
                case "voxDnaLab": return createVoxV7Template("Sci-Fi DNA Split Lab HUD", "cyberLab", "dnaHelix", "waveChart", "hudCallout");
                case "voxMolClock": return createVoxV7Template("Molecular Clock & Time Gap", "whiteboardGrid", "dnaHelix", "waveChart", "timelineRail");
                case "blank": return createBlankTemplate("Blank 3D Studio");
                default: return createHarbourSyndicateTemplate();
            }
        }

        private static Project createVoxV7Template(String title, String surface, String t1, String t2, String t3) {
            Project p = new Project();
            p.title = title; p.boardStyle = surface; p.aspect = "16:9"; p.durationSec = 14f; p.is3D = true;
            p.vignetteStrength = "cyberLab".equals(surface) ? 0.55f : 0.22f;
            p.sunShadowStrength = "cyberLab".equals(surface) ? 0f : 0.35f;
            p.whiteboardFrame = "whiteboardGrid".equals(surface) || "whiteboardMath".equals(surface);
            p.lineBoilFps = "cyberLab".equals(surface) ? 0 : 12;

            BoardElement e1 = new BoardElement();
            e1.id = "v7_1"; e1.type = t1; e1.title = "PRIMARY METRIC"; e1.x = -330; e1.y = -40; e1.width = 300; e1.height = 175;
            e1.odoStart = 0; e1.odoEnd = 1000000; e1.odoSuffix = " YRS"; e1.odoStyle = "whiteboardRoll";
            e1.startSec = 0f; e1.endSec = 14f; e1.trackLaneId = "lane_1"; e1.layerOrder = 0; e1.inAnim = "paperScrollUnroll";

            BoardElement e2 = new BoardElement();
            e2.id = "v7_2"; e2.type = t2; e2.title = "KEY EVIDENCE"; e2.x = 30; e2.y = -20; e2.width = 240; e2.height = 220;
            e2.doodleKind = "eye"; e2.startSec = 1.2f; e2.endSec = 14f; e2.trackLaneId = "lane_2"; e2.layerOrder = 1; e2.inAnim = "popBounce";

            BoardElement e3 = new BoardElement();
            e3.id = "v7_3"; e3.type = t3; e3.title = "TIMELINE ANALYSIS"; e3.x = 360; e3.y = 40; e3.width = 320; e3.height = 190;
            e3.body = "1M YRS, 500K, 100K, 10K, TODAY";
            e3.startSec = 2.4f; e3.endSec = 14f; e3.trackLaneId = "lane_3"; e3.layerOrder = 2; e3.inAnim = "laserScanIn";

            p.elements.add(e1); p.elements.add(e2); p.elements.add(e3);
            MotionEngine.autoChoreograph(p);
            return p;
        }

        private static Project createThemedTemplate(String title, String style, String aspect, String grade, String connStyle,
                                                    int accent, String t1, String t2, String t3, String shape3d) {
            Project p = new Project();
            p.title = title; p.boardStyle = style; p.aspect = aspect; p.colorGrade = grade;
            p.durationSec = 12f; p.is3D = true;

            BoardElement e1 = new BoardElement();
            e1.id = "tm_1"; e1.type = "suspect"; e1.title = t1; e1.body = "PRIMARY SUBJECT\nVerified intelligence dossier";
            e1.x = -340; e1.y = -40; e1.width = 250; e1.height = 290; e1.rotation = -4f; e1.pinStyle = "tapeCorners";
            e1.startSec = 0f; e1.endSec = 12f; e1.trackLaneId = "lane_1"; e1.layerOrder = 0; e1.accentColor = accent; e1.inAnim = "slideUp";

            BoardElement e2 = new BoardElement();
            e2.id = "tm_2"; e2.type = "dossier"; e2.title = t2; e2.body = "Source trace verified.\nCross-border signal logged.\nHigh priority review.";
            e2.x = 20; e2.y = -110; e2.width = 300; e2.height = 235; e2.rotation = 2f; e2.pinStyle = "pushpin"; e2.highlightLine = 1;
            e2.startSec = 1.0f; e2.endSec = 12f; e2.trackLaneId = "lane_2"; e2.layerOrder = 1; e2.accentColor = accent; e2.inAnim = "pop";

            BoardElement e3 = new BoardElement();
            e3.id = "tm_3"; e3.type = "shape3d"; e3.title = "3D OBJECT"; e3.shape3dType = shape3d; e3.shape3dStyle = "hologram";
            e3.x = 360; e3.y = 40; e3.width = 220; e3.height = 220; e3.z = 60f;
            e3.startSec = 1.8f; e3.endSec = 12f; e3.trackLaneId = "lane_3"; e3.layerOrder = 2; e3.accentColor = accent; e3.inAnim = "zoomIn"; e3.loopAnim = "float";

            BoardElement e4 = new BoardElement();
            e4.id = "tm_4"; e4.type = "text"; e4.title = t3; e4.textPreset = "netflix"; e4.textAnim = "trackingExpand";
            e4.x = 20; e4.y = 170; e4.width = 420; e4.height = 95; e4.accentColor = accent;
            e4.startSec = 2.6f; e4.endSec = 12f; e4.trackLaneId = "lane_4"; e4.layerOrder = 3; e4.inAnim = "fade";

            p.elements.add(e1); p.elements.add(e2); p.elements.add(e3); p.elements.add(e4);

            YarnConnection c1 = new YarnConnection(); c1.fromId = e1.id; c1.toId = e2.id; c1.label = "LINKED"; c1.color = accent; c1.style = connStyle; c1.pulse = true;
            YarnConnection c2 = new YarnConnection(); c2.fromId = e2.id; c2.toId = e3.id; c2.label = "3D INTEL"; c2.color = 0xFF4CC2FF; c2.style = connStyle; c2.pulse = true;
            p.connections.add(c1); p.connections.add(c2);

            MotionEngine.autoChoreograph(p);
            return p;
        }

        public static Project createHarbourSyndicateTemplate() {
            Project p = new Project();
            p.title = "Harbour Syndicate";
            p.aspect = "16:9"; p.resolution = 1080; p.fps = 30; p.durationSec = 14f;
            p.is3D = true; p.boardStyle = "cork";

            BoardElement e1 = new BoardElement();
            e1.id = "el_polaroid"; e1.type = "polaroid"; e1.title = "SUSPECT #04"; e1.body = "SPOTTED 02:14 AM";
            e1.x = -460; e1.y = 40; e1.width = 250; e1.height = 290; e1.rotation = -4f; e1.pinStyle = "tapeCorners";
            e1.startSec = 0f; e1.endSec = 14f; e1.trackLaneId = "lane_1"; e1.layerOrder = 0; e1.accentColor = 0xFFD32F2F; e1.inAnim = "fade";

            BoardElement e2 = new BoardElement();
            e2.id = "el_sticky"; e2.type = "sticky"; e2.title = "NO ALIBI!!"; e2.body = "Check diplomatic\npassport log #317.\nPier 14 camera dark.";
            e2.x = -210; e2.y = -170; e2.width = 250; e2.height = 220; e2.rotation = -6f; e2.pinStyle = "pushpin";
            e2.startSec = 0f; e2.endSec = 10.5f; e2.trackLaneId = "lane_2"; e2.layerOrder = 1; e2.accentColor = 0xFFFBC02D; e2.inAnim = "pop";

            BoardElement e3 = new BoardElement();
            e3.id = "el_audio"; e3.type = "audio_card"; e3.title = "BURNER CALL"; e3.body = "\"Switch the manifest. The plane leaves Zurich at dawn.\"";
            e3.x = 60; e3.y = -40; e3.width = 330; e3.height = 195; e3.rotation = 2f; e3.pinStyle = "tape";
            e3.startSec = 1.0f; e3.endSec = 14f; e3.trackLaneId = "lane_3"; e3.layerOrder = 2; e3.accentColor = 0xFF1E88E5; e3.inAnim = "slideUp";

            BoardElement e4 = new BoardElement();
            e4.id = "el_dossier"; e4.type = "dossier"; e4.title = "OFFSHORE LEDGER #09"; e4.body = "Wire transfer $4.8M\nBeneficiary signature matches V.\nEncrypted key sent from Pier 14.";
            e4.x = 420; e4.y = -210; e4.width = 310; e4.height = 250; e4.rotation = 3f; e4.highlightLine = 0; e4.pinStyle = "tapeRed";
            e4.startSec = 2.0f; e4.endSec = 14f; e4.trackLaneId = "lane_4"; e4.layerOrder = 3; e4.accentColor = 0xFFE53935; e4.inAnim = "pop";

            BoardElement e5 = new BoardElement();
            e5.id = "el_radar"; e5.type = "radar"; e5.title = "EXTRACTION POINT"; e5.body = "47.4582° N, 8.5555° E • FLIGHT PATH";
            e5.x = 440; e5.y = 95; e5.width = 300; e5.height = 225; e5.rotation = -2f; e5.pinStyle = "pushpin";
            e5.startSec = 2.0f; e5.endSec = 12.0f; e5.trackLaneId = "lane_5"; e5.layerOrder = 4; e5.accentColor = 0xFF00ACC1; e5.inAnim = "zoomIn";

            BoardElement e6 = new BoardElement();
            e6.id = "el_marker"; e6.type = "marker_circle"; e6.title = "MARKER CIRCLE"; e6.body = ""; e6.markerShape = "circle";
            e6.x = 60; e6.y = -40; e6.width = 365; e6.height = 225; e6.rotation = -3f;
            e6.startSec = 3.5f; e6.endSec = 14f; e6.trackLaneId = "lane_6"; e6.layerOrder = 5; e6.accentColor = 0xFFD50000; e6.inAnim = "none";

            BoardElement e7 = new BoardElement();
            e7.id = "el_stamp"; e7.type = "stamp"; e7.title = "CONFIDENTIAL"; e7.body = "";
            e7.x = 420; e7.y = -210; e7.width = 240; e7.height = 84; e7.rotation = -14f;
            e7.startSec = 8.4f; e7.endSec = 14f; e7.trackLaneId = "lane_7"; e7.layerOrder = 6; e7.accentColor = 0xFFD50000; e7.inAnim = "slam";

            p.elements.add(e1); p.elements.add(e2); p.elements.add(e3);
            p.elements.add(e4); p.elements.add(e5); p.elements.add(e6); p.elements.add(e7);

            YarnConnection c1 = new YarnConnection(); c1.fromId = e1.id; c1.toId = e2.id; c1.label = "BURNER CALL"; c1.color = 0xFFFFCA28; c1.style = "yarn";
            YarnConnection c2 = new YarnConnection(); c2.fromId = e2.id; c2.toId = e3.id; c2.label = "INSIDER ACCESS"; c2.color = 0xFFE53935; c2.style = "yarn";
            YarnConnection c3 = new YarnConnection(); c3.fromId = e3.id; c3.toId = e5.id; c3.label = "FLIGHT PATH"; c3.color = 0xFFE53935; c3.style = "arrow";
            YarnConnection c4 = new YarnConnection(); c4.fromId = e4.id; c4.toId = e5.id; c4.label = "SHELL VAULT"; c4.color = 0xFF29B6F6; c4.dashed = true; c4.style = "dashedArrow";
            p.connections.add(c1); p.connections.add(c2); p.connections.add(c3); p.connections.add(c4);

            CameraKeyframe k0 = new CameraKeyframe(); k0.timeSec = 0f; k0.posX = -180; k0.posY = -40; k0.zoom = 1.05f; k0.yawY = -6f; k0.spinZ = -1f;
            CameraKeyframe k1 = new CameraKeyframe(); k1.timeSec = 4.5f; k1.posX = 40; k1.posY = -45; k1.zoom = 1.25f; k1.yawY = 3f; k1.spinZ = 1.5f;
            CameraKeyframe k2 = new CameraKeyframe(); k2.timeSec = 9.0f; k2.posX = 360; k2.posY = -30; k2.zoom = 1.18f; k2.yawY = 8f; k2.spinZ = -2f;
            CameraKeyframe k3 = new CameraKeyframe(); k3.timeSec = 14.0f; k3.posX = 20; k3.posY = -10; k3.zoom = 0.78f; k3.yawY = 0f; k3.spinZ = 0f;
            p.cameraKeyframes.add(k0); p.cameraKeyframes.add(k1); p.cameraKeyframes.add(k2); p.cameraKeyframes.add(k3);
            return p;
        }

        public static Project createBlankTemplate(String title) {
            Project p = new Project();
            p.title = (title == null || title.trim().isEmpty()) ? "Untitled 3D Board" : title.trim();
            p.durationSec = 12f; p.boardStyle = "noir";
            CameraKeyframe k0 = new CameraKeyframe(); k0.timeSec = 0f; k0.zoom = 1.0f;
            p.cameraKeyframes.add(k0);
            return p;
        }

        public static Project createBirthdayTemplate(String title, String boardStyle, String aspect) {
            Project p = new Project();
            p.title = title; p.aspect = aspect; p.resolution = 1080; p.fps = 30;
            p.durationSec = 14f; p.is3D = true; p.boardStyle = boardStyle; p.vignetteStrength = 0.45f;

            BoardElement e1 = new BoardElement();
            e1.id = "bd_mem1"; e1.type = "polaroid"; e1.title = "BEST MEMORIES"; e1.body = "HAPPY BIRTHDAY!";
            e1.x = -340; e1.y = -20; e1.width = 250; e1.height = 290; e1.rotation = -6f; e1.pinStyle = "tapeCorners";
            e1.startSec = 0f; e1.endSec = 14f; e1.trackLaneId = "lane_1"; e1.layerOrder = 0; e1.accentColor = 0xFFE91E63; e1.inAnim = "pop"; e1.loopAnim = "float";

            BoardElement e2 = new BoardElement();
            e2.id = "bd_wish"; e2.type = "sticky"; e2.title = "MAKE A WISH!"; e2.body = "Wishing you endless\njoy, magic & unforgettable\nadventures ahead!";
            e2.x = 10; e2.y = -50; e2.width = 270; e2.height = 220; e2.rotation = 2f; e2.pinStyle = "pushpin";
            e2.startSec = 0.6f; e2.endSec = 14f; e2.trackLaneId = "lane_2"; e2.layerOrder = 1; e2.accentColor = 0xFFFFD54F; e2.inAnim = "slideUp";

            BoardElement e3 = new BoardElement();
            e3.id = "bd_mem2"; e3.type = "polaroid"; e3.title = "CHEERS TO YOU"; e3.body = "CELEBRATION NIGHT";
            e3.x = 360; e3.y = 30; e3.width = 250; e3.height = 290; e3.rotation = 5f; e3.pinStyle = "tapeCorners";
            e3.startSec = 1.4f; e3.endSec = 14f; e3.trackLaneId = "lane_3"; e3.layerOrder = 2; e3.accentColor = 0xFFFFB300; e3.inAnim = "pop";

            p.elements.add(e1); p.elements.add(e2); p.elements.add(e3);
            YarnConnection c1 = new YarnConnection(); c1.fromId = e1.id; c1.toId = e2.id; c1.label = "GOLDEN MOMENTS"; c1.color = 0xFFFFD54F; c1.style = "neon";
            YarnConnection c2 = new YarnConnection(); c2.fromId = e2.id; c2.toId = e3.id; c2.label = "CELEBRATE"; c2.color = 0xFFF48FB1; c2.style = "neon";
            p.connections.add(c1); p.connections.add(c2);

            CameraKeyframe k0 = new CameraKeyframe(); k0.timeSec = 0f; k0.posX = -260; k0.posY = -10; k0.zoom = 1.15f; k0.yawY = -5f;
            CameraKeyframe k1 = new CameraKeyframe(); k1.timeSec = 5f; k1.posX = 20; k1.posY = -30; k1.zoom = 1.25f; k1.yawY = 2f;
            CameraKeyframe k2 = new CameraKeyframe(); k2.timeSec = 10f; k2.posX = 320; k2.posY = 20; k2.zoom = 1.15f; k2.yawY = 6f;
            CameraKeyframe k3 = new CameraKeyframe(); k3.timeSec = 14f; k3.posX = 0; k3.posY = 0; k3.zoom = 0.82f; k3.yawY = 0f;
            p.cameraKeyframes.add(k0); p.cameraKeyframes.add(k1); p.cameraKeyframes.add(k2); p.cameraKeyframes.add(k3);
            return p;
        }

        public static Project createEditorialExplainerTemplate(String title, String boardStyle) {
            Project p = new Project();
            p.title = title; p.aspect = "16:9"; p.resolution = 1080; p.fps = 30;
            p.durationSec = 14f; p.is3D = true; p.boardStyle = boardStyle; p.vignetteStrength = 0.28f; p.gridOpacity = 0.35f;

            BoardElement e1 = new BoardElement();
            e1.id = "ed_news"; e1.type = "newspaper"; e1.title = "SPECIAL REPORT"; e1.body = "Global supply chain shifts revealed in newly published economic audit.";
            e1.x = -290; e1.y = -30; e1.width = 330; e1.height = 240; e1.rotation = -2f; e1.pinStyle = "tape";
            e1.startSec = 0f; e1.endSec = 14f; e1.trackLaneId = "lane_1"; e1.layerOrder = 0; e1.inAnim = "slideUp";

            BoardElement e2 = new BoardElement();
            e2.id = "ed_doc"; e2.type = "dossier"; e2.title = "KEY FINDING #01"; e2.body = "1. Primary metric rose +42% YoY\n2. Infrastructure scaled across 14 hubs\n3. Verified from official dataset.";
            e2.x = 240; e2.y = 20; e2.width = 320; e2.height = 245; e2.rotation = 2f; e2.highlightLine = 0; e2.pinStyle = "tapeDouble";
            e2.startSec = 1.5f; e2.endSec = 14f; e2.trackLaneId = "lane_2"; e2.layerOrder = 1; e2.inAnim = "pop";

            BoardElement e3 = new BoardElement();
            e3.id = "ed_circle"; e3.type = "marker_circle"; e3.title = "HIGHLIGHT"; e3.body = ""; e3.markerShape = "circle";
            e3.x = 240; e3.y = 20; e3.width = 350; e3.height = 265; e3.rotation = -1f;
            e3.startSec = 3.2f; e3.endSec = 14f; e3.trackLaneId = "lane_3"; e3.layerOrder = 2; e3.accentColor = 0xFFE5383B;

            p.elements.add(e1); p.elements.add(e2); p.elements.add(e3);
            YarnConnection c1 = new YarnConnection(); c1.fromId = e1.id; c1.toId = e2.id; c1.label = "CAUSAL LINK"; c1.color = 0xFFE5383B; c1.style = "arrow";
            p.connections.add(c1);

            CameraKeyframe k0 = new CameraKeyframe(); k0.timeSec = 0f; k0.posX = -220; k0.posY = -20; k0.zoom = 1.15f;
            CameraKeyframe k1 = new CameraKeyframe(); k1.timeSec = 6f; k1.posX = 220; k1.posY = 15; k1.zoom = 1.2f;
            CameraKeyframe k2 = new CameraKeyframe(); k2.timeSec = 14f; k2.posX = 0; k2.posY = 0; k2.zoom = 0.85f;
            p.cameraKeyframes.add(k0); p.cameraKeyframes.add(k1); p.cameraKeyframes.add(k2);
            return p;
        }
    }
}
