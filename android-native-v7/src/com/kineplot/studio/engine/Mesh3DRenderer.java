package com.kineplot.studio.engine;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import com.kineplot.studio.model.ProjectModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 100% Pure Native Android Real-Time 3D Polyhedra Renderer (v7.2.0).
 * Implements ALL 20 3D Shapes from studio.html SHAPES_3D_LIST + all 5 shading styles
 * (solidWire, solid, hologram, glass, wireframe) with Painter's Z-sorting & Lambert shading.
 */
public final class Mesh3DRenderer {

    public static final String[][] SHAPES_3D = {
            {"cube",        "Cube"},
            {"sphere",      "Sphere / Globe"},
            {"pyramid",     "Pyramid"},
            {"cone",        "Cone"},
            {"cylinder",    "Cylinder"},
            {"torus",       "Torus Ring"},
            {"prism",       "Tri Prism"},
            {"hexPrism",    "Hex Prism"},
            {"octahedron",  "Octahedron"},
            {"diamond",     "Diamond"},
            {"icosahedron", "Icosahedron"},
            {"ring",        "Orbital Ring"},
            {"capsule",     "Capsule"},
            {"star3d",      "Star 3D"},
            {"arrow3d",     "3D Arrow"},
            {"pushpin3d",   "Pushpin 3D"},
            {"magnifier3d", "Magnifier"},
            {"briefcase3d", "Evidence Case"},
            {"radarDish3d", "Radar Dish"},
            {"dnaHelix3d",  "DNA Helix"}
    };

    public static final String[] STYLES = {"solidWire", "solid", "hologram", "glass", "wireframe"};
    public static final String[] STYLE_LABELS = {"Solid+Wire", "Solid", "Hologram", "Glass", "Wireframe"};

    private static class Mesh {
        final List<float[]> verts = new ArrayList<>();
        final List<int[]> faces = new ArrayList<>();
        final List<int[]> edges = new ArrayList<>();

        int addV(float x, float y, float z) {
            verts.add(new float[]{x, y, z});
            return verts.size() - 1;
        }

        void addBox(float cx, float cy, float cz, float sx, float sy, float sz) {
            int b = verts.size();
            float hx = sx * 0.5f, hy = sy * 0.5f, hz = sz * 0.5f;
            addV(cx - hx, cy - hy, cz - hz); addV(cx + hx, cy - hy, cz - hz);
            addV(cx + hx, cy + hy, cz - hz); addV(cx - hx, cy + hy, cz - hz);
            addV(cx - hx, cy - hy, cz + hz); addV(cx + hx, cy - hy, cz + hz);
            addV(cx + hx, cy + hy, cz + hz); addV(cx - hx, cy + hy, cz + hz);
            faces.add(new int[]{b + 4, b + 5, b + 6, b + 7});
            faces.add(new int[]{b + 1, b, b + 3, b + 2});
            faces.add(new int[]{b, b + 4, b + 7, b + 3});
            faces.add(new int[]{b + 5, b + 1, b + 2, b + 6});
            faces.add(new int[]{b + 3, b + 7, b + 6, b + 2});
            faces.add(new int[]{b, b + 1, b + 5, b + 4});
        }

        void addCylinder(float cx, float cy, float cz, float rTop, float rBot, float h, int segs) {
            int topC = addV(cx, cy - h * 0.5f, cz);
            int botC = addV(cx, cy + h * 0.5f, cz);
            int[] topR = new int[segs], botR = new int[segs];
            for (int i = 0; i < segs; i++) {
                double a = (i / (double) segs) * Math.PI * 2.0;
                topR[i] = addV(cx + (float) Math.cos(a) * rTop, cy - h * 0.5f, cz + (float) Math.sin(a) * rTop);
                botR[i] = addV(cx + (float) Math.cos(a) * rBot, cy + h * 0.5f, cz + (float) Math.sin(a) * rBot);
            }
            for (int i = 0; i < segs; i++) {
                int j = (i + 1) % segs;
                faces.add(new int[]{topR[i], topR[j], botR[j], botR[i]});
                if (rTop > 0.01f) faces.add(new int[]{topC, topR[j], topR[i]});
                if (rBot > 0.01f) faces.add(new int[]{botC, botR[i], botR[j]});
            }
        }

        void addSphere(float cx, float cy, float cz, float r, int latSegs, int lonSegs) {
            int[][] grid = new int[latSegs + 1][lonSegs];
            for (int la = 0; la <= latSegs; la++) {
                double phi = (la / (double) latSegs) * Math.PI;
                float y = cy - (float) Math.cos(phi) * r;
                float sr = (float) Math.sin(phi) * r;
                for (int lo = 0; lo < lonSegs; lo++) {
                    double th = (lo / (double) lonSegs) * Math.PI * 2.0;
                    grid[la][lo] = addV(cx + (float) Math.cos(th) * sr, y, cz + (float) Math.sin(th) * sr);
                }
            }
            for (int la = 0; la < latSegs; la++) {
                for (int lo = 0; lo < lonSegs; lo++) {
                    int nlo = (lo + 1) % lonSegs;
                    faces.add(new int[]{grid[la][lo], grid[la][nlo], grid[la + 1][nlo], grid[la + 1][lo]});
                }
            }
        }

        void addTorus(float cx, float cy, float cz, float R, float r, int major, int minor) {
            int[][] grid = new int[major][minor];
            for (int i = 0; i < major; i++) {
                double u = (i / (double) major) * Math.PI * 2.0;
                float cu = (float) Math.cos(u), su = (float) Math.sin(u);
                for (int j = 0; j < minor; j++) {
                    double v = (j / (double) minor) * Math.PI * 2.0;
                    float rad = R + r * (float) Math.cos(v);
                    grid[i][j] = addV(cx + rad * cu, cy + r * (float) Math.sin(v), cz + rad * su);
                }
            }
            for (int i = 0; i < major; i++) {
                int ni = (i + 1) % major;
                for (int j = 0; j < minor; j++) {
                    int nj = (j + 1) % minor;
                    faces.add(new int[]{grid[i][j], grid[ni][j], grid[ni][nj], grid[i][nj]});
                }
            }
        }
    }

    private static final Map<String, Mesh> CACHE = new HashMap<>();

    private static Mesh getMesh(String kind) {
        String key = (kind == null || kind.isEmpty()) ? "cube" : kind;
        Mesh cached = CACHE.get(key);
        if (cached != null) return cached;
        Mesh m = new Mesh();
        switch (key) {
            case "sphere":
                m.addSphere(0, 0, 0, 0.92f, 8, 12);
                break;
            case "pyramid": {
                int apex = m.addV(0, -0.92f, 0);
                int b0 = m.addV(-0.85f, 0.75f, -0.85f), b1 = m.addV(0.85f, 0.75f, -0.85f);
                int b2 = m.addV(0.85f, 0.75f, 0.85f), b3 = m.addV(-0.85f, 0.75f, 0.85f);
                m.faces.add(new int[]{apex, b1, b0}); m.faces.add(new int[]{apex, b2, b1});
                m.faces.add(new int[]{apex, b3, b2}); m.faces.add(new int[]{apex, b0, b3});
                m.faces.add(new int[]{b0, b1, b2, b3});
                break;
            }
            case "cone":
                m.addCylinder(0, 0.05f, 0, 0.02f, 0.86f, 1.68f, 14);
                break;
            case "cylinder":
                m.addCylinder(0, 0, 0, 0.72f, 0.72f, 1.55f, 14);
                break;
            case "torus":
                m.addTorus(0, 0, 0, 0.72f, 0.28f, 16, 8);
                break;
            case "prism":
                m.addCylinder(0, 0, 0, 0.85f, 0.85f, 1.45f, 3);
                break;
            case "hexPrism":
                m.addCylinder(0, 0, 0, 0.82f, 0.82f, 1.45f, 6);
                break;
            case "octahedron": {
                int t = m.addV(0, -0.96f, 0), bt = m.addV(0, 0.96f, 0);
                int[] eq = {m.addV(0.88f, 0, 0), m.addV(0, 0, 0.88f), m.addV(-0.88f, 0, 0), m.addV(0, 0, -0.88f)};
                for (int i = 0; i < 4; i++) {
                    int j = (i + 1) % 4;
                    m.faces.add(new int[]{t, eq[i], eq[j]});
                    m.faces.add(new int[]{bt, eq[j], eq[i]});
                }
                break;
            }
            case "diamond": {
                int crown = m.addV(0, -0.78f, 0), tip = m.addV(0, 1.02f, 0);
                int segs = 8;
                int[] topR = new int[segs], midR = new int[segs];
                for (int i = 0; i < segs; i++) {
                    double a = (i / (double) segs) * Math.PI * 2.0;
                    topR[i] = m.addV((float) Math.cos(a) * 0.56f, -0.58f, (float) Math.sin(a) * 0.56f);
                    midR[i] = m.addV((float) Math.cos(a) * 0.92f, -0.18f, (float) Math.sin(a) * 0.92f);
                }
                for (int i = 0; i < segs; i++) {
                    int j = (i + 1) % segs;
                    m.faces.add(new int[]{crown, topR[j], topR[i]});
                    m.faces.add(new int[]{topR[i], topR[j], midR[j], midR[i]});
                    m.faces.add(new int[]{midR[i], midR[j], tip});
                }
                break;
            }
            case "icosahedron": {
                float phi = (1f + (float) Math.sqrt(5.0)) * 0.5f;
                float s = 0.52f;
                float[][] v = {
                        {-1, phi, 0}, {1, phi, 0}, {-1, -phi, 0}, {1, -phi, 0},
                        {0, -1, phi}, {0, 1, phi}, {0, -1, -phi}, {0, 1, -phi},
                        {phi, 0, -1}, {phi, 0, 1}, {-phi, 0, -1}, {-phi, 0, 1}
                };
                for (float[] p : v) m.addV(p[0] * s, p[1] * s, p[2] * s);
                int[][] f = {
                        {0, 11, 5}, {0, 5, 1}, {0, 1, 7}, {0, 7, 10}, {0, 10, 11},
                        {1, 5, 9}, {5, 11, 4}, {11, 10, 2}, {10, 7, 6}, {7, 1, 8},
                        {3, 9, 4}, {3, 4, 2}, {3, 2, 6}, {3, 6, 8}, {3, 8, 9},
                        {4, 9, 5}, {2, 4, 11}, {6, 2, 10}, {8, 6, 7}, {9, 8, 1}
                };
                for (int[] tri : f) m.faces.add(tri);
                break;
            }
            case "ring":
                m.addTorus(0, 0, 0, 0.86f, 0.12f, 18, 6);
                break;
            case "capsule":
                m.addCylinder(0, 0, 0, 0.48f, 0.48f, 0.95f, 12);
                m.addSphere(0, -0.48f, 0, 0.48f, 5, 10);
                m.addSphere(0, 0.48f, 0, 0.48f, 5, 10);
                break;
            case "star3d": {
                int fC = m.addV(0, 0, 0.36f), bC = m.addV(0, 0, -0.36f);
                int[] pts = new int[10];
                for (int i = 0; i < 10; i++) {
                    double a = (i / 10.0) * Math.PI * 2.0 - Math.PI * 0.5;
                    float rad = (i % 2 == 0) ? 0.98f : 0.42f;
                    pts[i] = m.addV((float) Math.cos(a) * rad, (float) Math.sin(a) * rad, 0);
                }
                for (int i = 0; i < 10; i++) {
                    int j = (i + 1) % 10;
                    m.faces.add(new int[]{fC, pts[i], pts[j]});
                    m.faces.add(new int[]{bC, pts[j], pts[i]});
                }
                break;
            }
            case "arrow3d":
                m.addBox(-0.34f, 0, 0, 0.92f, 0.34f, 0.34f);
                m.addBox(0.32f, 0, 0, 0.55f, 0.72f, 0.36f);
                break;
            case "pushpin3d":
                m.addCylinder(0, -0.62f, 0, 0.56f, 0.46f, 0.26f, 12);
                m.addCylinder(0, -0.22f, 0, 0.24f, 0.38f, 0.56f, 10);
                m.addCylinder(0, 0.45f, 0, 0.08f, 0.02f, 0.85f, 8);
                break;
            case "magnifier3d":
                m.addTorus(-0.15f, -0.2f, 0, 0.56f, 0.10f, 14, 6);
                m.addBox(0.42f, 0.46f, 0, 0.22f, 0.76f, 0.22f);
                break;
            case "briefcase3d":
                m.addBox(0, 0.10f, 0, 1.48f, 1.02f, 0.46f);
                m.addBox(0, -0.52f, 0, 0.54f, 0.22f, 0.16f);
                break;
            case "radarDish3d":
                m.addCylinder(0, -0.10f, 0, 0.92f, 0.25f, 0.45f, 14);
                m.addCylinder(0, 0.42f, 0, 0.14f, 0.38f, 0.65f, 10);
                break;
            case "dnaHelix3d": {
                int steps = 16;
                int prevA = -1, prevB = -1;
                for (int i = 0; i < steps; i++) {
                    float y = -0.9f + (i / (float) (steps - 1)) * 1.8f;
                    double a = i * 0.58;
                    int va = m.addV((float) Math.cos(a) * 0.55f, y, (float) Math.sin(a) * 0.55f);
                    int vb = m.addV((float) Math.cos(a + Math.PI) * 0.55f, y, (float) Math.sin(a + Math.PI) * 0.55f);
                    m.edges.add(new int[]{va, vb});
                    if (prevA >= 0) { m.edges.add(new int[]{prevA, va}); m.edges.add(new int[]{prevB, vb}); }
                    prevA = va; prevB = vb;
                }
                break;
            }
            case "cube":
            default:
                m.addBox(0, 0, 0, 1.28f, 1.28f, 1.28f);
                break;
        }
        CACHE.put(key, m);
        return m;
    }

    public static void draw(Canvas canvas, RectF rect, ProjectModel.BoardElement el, float timeSec) {
        Mesh mesh = getMesh(el.shape3dType);
        float cx = rect.centerX();
        float cy = rect.centerY();
        float radius = Math.min(rect.width(), rect.height()) * 0.44f;

        float t = Math.max(0f, timeSec - el.startSec);
        double ax = Math.toRadians(el.tiltX + t * el.spinX * 36f + 18f);
        double ay = Math.toRadians(el.tiltY + t * el.spinY * 45f + 28f);
        double az = Math.toRadians(t * el.spinZ * 30f);

        float cosX = (float) Math.cos(ax), sinX = (float) Math.sin(ax);
        float cosY = (float) Math.cos(ay), sinY = (float) Math.sin(ay);
        float cosZ = (float) Math.cos(az), sinZ = (float) Math.sin(az);

        int n = mesh.verts.size();
        float[][] tv = new float[n][3];
        float[][] pv = new float[n][2];
        float fov = 3.2f;
        for (int i = 0; i < n; i++) {
            float[] v = mesh.verts.get(i);
            float x = v[0], y = v[1], z = v[2];
            // Rotate Y
            float x1 = x * cosY + z * sinY;
            float z1 = -x * sinY + z * cosY;
            // Rotate X
            float y2 = y * cosX - z1 * sinX;
            float z2 = y * sinX + z1 * cosX;
            // Rotate Z
            float x3 = x1 * cosZ - y2 * sinZ;
            float y3 = x1 * sinZ + y2 * cosZ;
            tv[i][0] = x3; tv[i][1] = y3; tv[i][2] = z2;
            float persp = fov / (fov + 2.4f - z2);
            pv[i][0] = cx + x3 * radius * persp;
            pv[i][1] = cy + y3 * radius * persp;
        }

        int baseCol = el.accentColor != 0 ? el.accentColor : 0xFF4CC2FF;
        int br = Color.red(baseCol), bg = Color.green(baseCol), bb = Color.blue(baseCol);
        String style = el.shape3dStyle != null ? el.shape3dStyle : "solidWire";

        Paint fillP = new Paint(Paint.ANTI_ALIAS_FLAG);
        fillP.setStyle(Paint.Style.FILL);
        Paint wireP = new Paint(Paint.ANTI_ALIAS_FLAG);
        wireP.setStyle(Paint.Style.STROKE);
        wireP.setStrokeWidth("hologram".equals(style) ? 2.1f : 1.5f);

        // Sort faces back-to-front by average Z
        List<float[]> order = new ArrayList<>(mesh.faces.size());
        for (int fi = 0; fi < mesh.faces.size(); fi++) {
            int[] f = mesh.faces.get(fi);
            float zSum = 0f;
            for (int vi : f) zSum += tv[vi][2];
            order.add(new float[]{fi, zSum / f.length});
        }
        Collections.sort(order, (a, b) -> Float.compare(a[1], b[1]));

        Path path = new Path();
        for (float[] entry : order) {
            int[] f = mesh.faces.get((int) entry[0]);
            if (f.length < 3) continue;
            // Compute face normal for Lambert shading
            float[] v0 = tv[f[0]], v1 = tv[f[1]], v2 = tv[f[2]];
            float ux = v1[0] - v0[0], uy = v1[1] - v0[1], uz = v1[2] - v0[2];
            float wx = v2[0] - v0[0], wy = v2[1] - v0[1], wz = v2[2] - v0[2];
            float nx = uy * wz - uz * wy, ny = uz * wx - ux * wz, nz = ux * wy - uy * wx;
            float nlen = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            float shade = 0.55f;
            if (nlen > 0.0001f) {
                float dot = (nx * (-0.35f) + ny * (-0.55f) + nz * 0.76f) / nlen;
                shade = Math.max(0.24f, Math.min(1.18f, 0.42f + Math.abs(dot) * 0.72f));
            }
            path.reset();
            path.moveTo(pv[f[0]][0], pv[f[0]][1]);
            for (int k = 1; k < f.length; k++) path.lineTo(pv[f[k]][0], pv[f[k]][1]);
            path.close();

            int sr = Math.min(255, Math.round(br * shade));
            int sg = Math.min(255, Math.round(bg * shade));
            int sb = Math.min(255, Math.round(bb * shade));

            if (!"wireframe".equals(style)) {
                int alpha = "glass".equals(style) ? 95 : ("hologram".equals(style) ? 72 : 230);
                fillP.setColor(Color.argb(alpha, sr, sg, sb));
                canvas.drawPath(path, fillP);
            }
            boolean drawWire = "wireframe".equals(style) || "hologram".equals(style) || "glass".equals(style)
                    || ("solidWire".equals(style) && el.shape3dWireframe);
            if (drawWire) {
                int wAlpha = "wireframe".equals(style) ? 240 : ("hologram".equals(style) ? 220 : 140);
                int wireTint = (el.badgeColor != 0 && el.badgeColor != 0xFFE5383B)
                        ? el.badgeColor
                        : ("hologram".equals(style) ? 0xFF4CC2FF : 0xFFFFFFFF);
                wireP.setColor((wAlpha << 24) | (wireTint & 0x00FFFFFF));
                canvas.drawPath(path, wireP);
            }
        }

        // Draw explicit wireframe edges (e.g. DNA helix strands + rungs)
        if (!mesh.edges.isEmpty()) {
            wireP.setStrokeWidth(3.2f);
            wireP.setColor(baseCol);
            for (int[] e : mesh.edges) {
                canvas.drawLine(pv[e[0]][0], pv[e[0]][1], pv[e[1]][0], pv[e[1]][1], wireP);
            }
            fillP.setColor(0xFFF5F6F8);
            for (int i = 0; i < n; i++) {
                canvas.drawCircle(pv[i][0], pv[i][1], 4.5f, fillP);
            }
        }
    }
}
