package com.kineplot.studio.storage;

import android.content.Context;

import com.kineplot.studio.model.ProjectModel;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class ProjectRepository {
    private final File projectsDir;

    public ProjectRepository(Context ctx) {
        projectsDir = new File(ctx.getFilesDir(), "kineplot_projects");
        if (!projectsDir.exists()) projectsDir.mkdirs();
    }

    public List<ProjectModel.Project> listProjects() {
        List<ProjectModel.Project> list = new ArrayList<>();
        File[] files = projectsDir.listFiles((dir, name) -> name.endsWith(".json"));
        if (files != null) {
            for (File f : files) {
                try {
                    String text = readFile(f);
                    ProjectModel.Project p = ProjectModel.Project.fromJson(new JSONObject(text));
                    list.add(p);
                } catch (Exception ignored) {}
            }
        }
        if (list.isEmpty()) {
            ProjectModel.Project demo = ProjectModel.Project.createHarbourSyndicateTemplate();
            saveProject(demo);
            list.add(demo);
        }
        Collections.sort(list, (a, b) -> Long.compare(b.updatedAt, a.updatedAt));
        return list;
    }

    public ProjectModel.Project loadProject(String id) {
        if (id == null) return null;
        File f = new File(projectsDir, sanitize(id) + ".json");
        if (!f.exists()) return null;
        try {
            return ProjectModel.Project.fromJson(new JSONObject(readFile(f)));
        } catch (Exception e) {
            return null;
        }
    }

    public boolean saveProject(ProjectModel.Project p) {
        if (p == null) return false;
        p.updatedAt = System.currentTimeMillis();
        File f = new File(projectsDir, sanitize(p.id) + ".json");
        try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write(p.toJson().toString(2).getBytes(StandardCharsets.UTF_8));
            fos.flush();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public boolean deleteProject(String id) {
        if (id == null) return false;
        File f = new File(projectsDir, sanitize(id) + ".json");
        return !f.exists() || f.delete();
    }

    private static String sanitize(String s) {
        return s.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    private static String readFile(File f) throws Exception {
        try (FileInputStream fis = new FileInputStream(f);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = fis.read(buf)) != -1) bos.write(buf, 0, n);
            return bos.toString("UTF-8");
        }
    }
}
