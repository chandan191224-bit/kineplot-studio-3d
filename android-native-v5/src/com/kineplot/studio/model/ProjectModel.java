package com.kineplot.studio.model;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public class ProjectModel {

    public static class CameraState {
        public float posX = 0f;
        public float posY = 0f;
        public float depthZ = 650f;
        public float zoom = 1.0f;
        public float spinZ = 0f;
        public float yawY = 0f;
        public float pitchX = 0f;

        public CameraState copy() {
            CameraState c = new CameraState();
            c.posX = posX; c.posY = posY; c.depthZ = depthZ;
            c.zoom = zoom; c.spinZ = spinZ; c.yawY = yawY; c.pitchX = pitchX;
            return c;
        }
    }

    public static class CameraKeyframe extends CameraState {
        public String id = UUID.randomUUID().toString().substring(0, 8);
        public float timeSec = 0f;

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("timeSec", timeSec);
            o.put("posX", posX);
            o.put("posY", posY);
            o.put("depthZ", depthZ);
            o.put("zoom", zoom);
            o.put("spinZ", spinZ);
            o.put("yawY", yawY);
            o.put("pitchX", pitchX);
            return o;
        }

        public static CameraKeyframe fromJson(JSONObject o) {
            CameraKeyframe k = new CameraKeyframe();
            k.id = o.optString("id", k.id);
            k.timeSec = (float) o.optDouble("timeSec", 0.0);
            k.posX = (float) o.optDouble("posX", 0.0);
            k.posY = (float) o.optDouble("posY", 0.0);
            k.depthZ = (float) o.optDouble("depthZ", 650.0);
            k.zoom = (float) o.optDouble("zoom", 1.0);
            k.spinZ = (float) o.optDouble("spinZ", 0.0);
            k.yawY = (float) o.optDouble("yawY", 0.0);
            k.pitchX = (float) o.optDouble("pitchX", 0.0);
            return k;
        }
    }

    public static class BoardElement {
        public String id = "el_" + UUID.randomUUID().toString().substring(0, 8);
        public String type = "sticky"; // polaroid, sticky, dossier, audio_card, radar, marker_circle, image, video, text
        public String title = "NEW NOTE";
        public String body = "Investigation detail...";
        public float x = 0f;
        public float y = 0f;
        public float z = 0f;
        public float width = 280f;
        public float height = 220f;
        public float rotation = 0f;
        public float startSec = 0f;
        public float endSec = 12f;
        public String trackLaneId = "";
        public int layerOrder = 0;
        public int accentColor = 0xFFE53935;
        public String mediaUri = "";
        public float mediaTrimStart = 0f;
        public boolean visible = true;
        public boolean locked = false;
        public String groupId = "";

        public BoardElement copy() {
            BoardElement b = new BoardElement();
            b.id = "el_" + UUID.randomUUID().toString().substring(0, 8);
            b.type = type; b.title = title; b.body = body;
            b.x = x; b.y = y; b.z = z;
            b.width = width; b.height = height; b.rotation = rotation;
            b.startSec = startSec; b.endSec = endSec;
            b.trackLaneId = trackLaneId; b.layerOrder = layerOrder;
            b.accentColor = accentColor; b.mediaUri = mediaUri;
            b.mediaTrimStart = mediaTrimStart;
            b.visible = visible; b.locked = locked; b.groupId = groupId;
            return b;
        }

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("type", type);
            o.put("title", title);
            o.put("body", body);
            o.put("x", x);
            o.put("y", y);
            o.put("z", z);
            o.put("width", width);
            o.put("height", height);
            o.put("rotation", rotation);
            o.put("startSec", startSec);
            o.put("endSec", endSec);
            o.put("trackLaneId", trackLaneId);
            o.put("layerOrder", layerOrder);
            o.put("accentColor", accentColor);
            o.put("mediaUri", mediaUri);
            o.put("mediaTrimStart", mediaTrimStart);
            o.put("visible", visible);
            o.put("locked", locked);
            o.put("groupId", groupId);
            return o;
        }

        public static BoardElement fromJson(JSONObject o) {
            BoardElement e = new BoardElement();
            e.id = o.optString("id", e.id);
            e.type = o.optString("type", "sticky");
            e.title = o.optString("title", "NOTE");
            e.body = o.optString("body", "");
            e.x = (float) o.optDouble("x", 0);
            e.y = (float) o.optDouble("y", 0);
            e.z = (float) o.optDouble("z", 0);
            e.width = (float) o.optDouble("width", 280);
            e.height = (float) o.optDouble("height", 220);
            e.rotation = (float) o.optDouble("rotation", 0);
            e.startSec = (float) o.optDouble("startSec", 0);
            e.endSec = (float) o.optDouble("endSec", 12);
            e.trackLaneId = o.optString("trackLaneId", e.id);
            e.layerOrder = o.optInt("layerOrder", 0);
            e.accentColor = o.optInt("accentColor", 0xFFE53935);
            e.mediaUri = o.optString("mediaUri", "");
            e.mediaTrimStart = (float) o.optDouble("mediaTrimStart", 0);
            e.visible = o.optBoolean("visible", true);
            e.locked = o.optBoolean("locked", false);
            e.groupId = o.optString("groupId", "");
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

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("fromId", fromId);
            o.put("toId", toId);
            o.put("label", label);
            o.put("color", color);
            o.put("dashed", dashed);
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
            return c;
        }
    }

    public static class Project {
        public String id = "proj_" + System.currentTimeMillis();
        public String title = "Harbour Syndicate";
        public String aspect = "16:9"; // 16:9, 9:16, 1:1
        public int resolution = 1080;
        public int fps = 30;
        public float durationSec = 14f;
        public boolean is3D = true;
        public String boardStyle = "cork"; // cork, dark_grid, slate
        public long createdAt = System.currentTimeMillis();
        public long updatedAt = System.currentTimeMillis();

        public final List<BoardElement> elements = new ArrayList<>();
        public final List<YarnConnection> connections = new ArrayList<>();
        public final List<CameraKeyframe> cameraKeyframes = new ArrayList<>();

        public int[] getExportDimensions(int resHeight) {
            if ("9:16".equals(aspect)) {
                int w = Math.round(resHeight * 9f / 16f / 2f) * 2;
                return new int[]{w, resHeight};
            } else if ("1:1".equals(aspect)) {
                return new int[]{resHeight, resHeight};
            } else {
                int w = Math.round(resHeight * 16f / 9f / 2f) * 2;
                return new int[]{w, resHeight};
            }
        }

        public CameraState evaluateCamera(float t) {
            if (cameraKeyframes.isEmpty()) return new CameraState();
            Collections.sort(cameraKeyframes, Comparator.comparingDouble(k -> k.timeSec));
            if (t <= cameraKeyframes.get(0).timeSec) return cameraKeyframes.get(0).copy();
            CameraKeyframe last = cameraKeyframes.get(cameraKeyframes.size() - 1);
            if (t >= last.timeSec) return last.copy();

            for (int i = 0; i < cameraKeyframes.size() - 1; i++) {
                CameraKeyframe a = cameraKeyframes.get(i);
                CameraKeyframe b = cameraKeyframes.get(i + 1);
                if (t >= a.timeSec && t <= b.timeSec) {
                    float span = Math.max(0.0001f, b.timeSec - a.timeSec);
                    float u = (t - a.timeSec) / span;
                    // Smooth cubic ease-in-out
                    float e = u < 0.5f ? 4f * u * u * u : 1f - (float) Math.pow(-2f * u + 2f, 3) / 2f;
                    CameraState c = new CameraState();
                    c.posX = a.posX + (b.posX - a.posX) * e;
                    c.posY = a.posY + (b.posY - a.posY) * e;
                    c.depthZ = a.depthZ + (b.depthZ - a.depthZ) * e;
                    c.zoom = a.zoom + (b.zoom - a.zoom) * e;
                    c.spinZ = a.spinZ + (b.spinZ - a.spinZ) * e;
                    c.yawY = a.yawY + (b.yawY - a.yawY) * e;
                    c.pitchX = a.pitchX + (b.pitchX - a.pitchX) * e;
                    return c;
                }
            }
            return last.copy();
        }

        public void upsertCameraKeyframe(float timeSec, CameraState state) {
            for (CameraKeyframe k : cameraKeyframes) {
                if (Math.abs(k.timeSec - timeSec) < 0.12f) {
                    k.posX = state.posX; k.posY = state.posY; k.depthZ = state.depthZ;
                    k.zoom = state.zoom; k.spinZ = state.spinZ; k.yawY = state.yawY; k.pitchX = state.pitchX;
                    return;
                }
            }
            CameraKeyframe nk = new CameraKeyframe();
            nk.timeSec = timeSec;
            nk.posX = state.posX; nk.posY = state.posY; nk.depthZ = state.depthZ;
            nk.zoom = state.zoom; nk.spinZ = state.spinZ; nk.yawY = state.yawY; nk.pitchX = state.pitchX;
            cameraKeyframes.add(nk);
            Collections.sort(cameraKeyframes, Comparator.comparingDouble(k -> k.timeSec));
        }

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("title", title);
            o.put("aspect", aspect);
            o.put("resolution", resolution);
            o.put("fps", fps);
            o.put("durationSec", durationSec);
            o.put("is3D", is3D);
            o.put("boardStyle", boardStyle);
            o.put("createdAt", createdAt);
            o.put("updatedAt", System.currentTimeMillis());

            JSONArray els = new JSONArray();
            for (BoardElement e : elements) els.put(e.toJson());
            o.put("elements", els);

            JSONArray conns = new JSONArray();
            for (YarnConnection c : connections) conns.put(c.toJson());
            o.put("connections", conns);

            JSONArray kfs = new JSONArray();
            for (CameraKeyframe k : cameraKeyframes) kfs.put(k.toJson());
            o.put("cameraKeyframes", kfs);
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
            p.createdAt = o.optLong("createdAt", System.currentTimeMillis());
            p.updatedAt = o.optLong("updatedAt", System.currentTimeMillis());

            JSONArray els = o.optJSONArray("elements");
            if (els != null) {
                for (int i = 0; i < els.length(); i++) {
                    JSONObject eo = els.optJSONObject(i);
                    if (eo != null) p.elements.add(BoardElement.fromJson(eo));
                }
            }
            JSONArray conns = o.optJSONArray("connections");
            if (conns != null) {
                for (int i = 0; i < conns.length(); i++) {
                    JSONObject co = conns.optJSONObject(i);
                    if (co != null) p.connections.add(YarnConnection.fromJson(co));
                }
            }
            JSONArray kfs = o.optJSONArray("cameraKeyframes");
            if (kfs != null) {
                for (int i = 0; i < kfs.length(); i++) {
                    JSONObject ko = kfs.optJSONObject(i);
                    if (ko != null) p.cameraKeyframes.add(CameraKeyframe.fromJson(ko));
                }
            }
            return p;
        }

        public static Project createHarbourSyndicateTemplate() {
            Project p = new Project();
            p.title = "Harbour Syndicate";
            p.aspect = "16:9";
            p.resolution = 1080;
            p.fps = 30;
            p.durationSec = 14f;
            p.is3D = true;
            p.boardStyle = "cork";

            BoardElement e1 = new BoardElement();
            e1.id = "el_polaroid"; e1.type = "polaroid"; e1.title = "SUSPECT #04"; e1.body = "SPOTTED 02:14 AM";
            e1.x = -460; e1.y = 40; e1.width = 250; e1.height = 290; e1.rotation = -4f;
            e1.startSec = 0f; e1.endSec = 14f; e1.trackLaneId = "lane_1"; e1.layerOrder = 0; e1.accentColor = 0xFFD32F2F;

            BoardElement e2 = new BoardElement();
            e2.id = "el_sticky"; e2.type = "sticky"; e2.title = "NO ALIBI!!"; e2.body = "Check diplomatic\npassport log #317.\nPier 14 camera dark.";
            e2.x = -210; e2.y = -170; e2.width = 250; e2.height = 220; e2.rotation = -6f;
            e2.startSec = 0f; e2.endSec = 10.5f; e2.trackLaneId = "lane_2"; e2.layerOrder = 1; e2.accentColor = 0xFFFBC02D;

            BoardElement e3 = new BoardElement();
            e3.id = "el_audio"; e3.type = "audio_card"; e3.title = "BURNER CALL"; e3.body = "\"Switch the manifest. The plane leaves Zurich at dawn.\"";
            e3.x = 60; e3.y = -40; e3.width = 330; e3.height = 195; e3.rotation = 2f;
            e3.startSec = 1.0f; e3.endSec = 14f; e3.trackLaneId = "lane_3"; e3.layerOrder = 2; e3.accentColor = 0xFF1E88E5;

            BoardElement e4 = new BoardElement();
            e4.id = "el_dossier"; e4.type = "dossier"; e4.title = "OFFSHORE LEDGER #09"; e4.body = "Wire transfer $4.8M\nBeneficiary signature matches V.\nEncrypted key sent from Pier 14.";
            e4.x = 420; e4.y = -210; e4.width = 310; e4.height = 250; e4.rotation = 3f;
            e4.startSec = 2.0f; e4.endSec = 14f; e4.trackLaneId = "lane_4"; e4.layerOrder = 3; e4.accentColor = 0xFFE53935;

            BoardElement e5 = new BoardElement();
            e5.id = "el_radar"; e5.type = "radar"; e5.title = "EXTRACTION POINT"; e5.body = "47.4582° N, 8.5555° E • FLIGHT PATH";
            e5.x = 440; e5.y = 95; e5.width = 300; e5.height = 225; e5.rotation = -2f;
            e5.startSec = 2.0f; e5.endSec = 12.0f; e5.trackLaneId = "lane_5"; e5.layerOrder = 4; e5.accentColor = 0xFF00ACC1;

            BoardElement e6 = new BoardElement();
            e6.id = "el_marker"; e6.type = "marker_circle"; e6.title = "MARKER CIRCLE"; e6.body = "";
            e6.x = 60; e6.y = -40; e6.width = 365; e6.height = 225; e6.rotation = -3f;
            e6.startSec = 3.5f; e6.endSec = 14f; e6.trackLaneId = "lane_6"; e6.layerOrder = 5; e6.accentColor = 0xFFD50000;

            p.elements.add(e1); p.elements.add(e2); p.elements.add(e3);
            p.elements.add(e4); p.elements.add(e5); p.elements.add(e6);

            YarnConnection c1 = new YarnConnection();
            c1.fromId = e1.id; c1.toId = e2.id; c1.label = "BURNER CALL"; c1.color = 0xFFFFCA28;
            YarnConnection c2 = new YarnConnection();
            c2.fromId = e2.id; c2.toId = e3.id; c2.label = "INSIDER ACCESS"; c2.color = 0xFFE53935;
            YarnConnection c3 = new YarnConnection();
            c3.fromId = e3.id; c3.toId = e5.id; c3.label = "FLIGHT PATH"; c3.color = 0xFFE53935;
            YarnConnection c4 = new YarnConnection();
            c4.fromId = e4.id; c4.toId = e5.id; c4.label = "SHELL VAULT"; c4.color = 0xFF29B6F6; c4.dashed = true;
            p.connections.add(c1); p.connections.add(c2); p.connections.add(c3); p.connections.add(c4);

            CameraKeyframe k0 = new CameraKeyframe();
            k0.timeSec = 0f; k0.posX = -180; k0.posY = -40; k0.zoom = 1.05f; k0.yawY = -6f; k0.spinZ = -1f;
            CameraKeyframe k1 = new CameraKeyframe();
            k1.timeSec = 4.5f; k1.posX = 40; k1.posY = -45; k1.zoom = 1.25f; k1.yawY = 3f; k1.spinZ = 1.5f;
            CameraKeyframe k2 = new CameraKeyframe();
            k2.timeSec = 9.0f; k2.posX = 360; k2.posY = -30; k2.zoom = 1.18f; k2.yawY = 8f; k2.spinZ = -2f;
            CameraKeyframe k3 = new CameraKeyframe();
            k3.timeSec = 14.0f; k3.posX = 20; k3.posY = -10; k3.zoom = 0.78f; k3.yawY = 0f; k3.spinZ = 0f;
            p.cameraKeyframes.add(k0); p.cameraKeyframes.add(k1); p.cameraKeyframes.add(k2); p.cameraKeyframes.add(k3);
            return p;
        }

        public static Project createBlankTemplate(String title) {
            Project p = new Project();
            p.title = (title == null || title.trim().isEmpty()) ? "Untitled 3D Board" : title.trim();
            p.durationSec = 12f;
            p.boardStyle = "dark_grid";
            CameraKeyframe k0 = new CameraKeyframe();
            k0.timeSec = 0f; k0.zoom = 1.0f;
            p.cameraKeyframes.add(k0);
            return p;
        }
    }
}
