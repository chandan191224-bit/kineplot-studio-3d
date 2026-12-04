package com.kineplot.studio.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import com.kineplot.studio.engine.BoardRenderer;
import com.kineplot.studio.model.ProjectModel;

/**
 * Renders a crisp miniature 3D board thumbnail preview for Hub Template & Project cards (matches index.html .card-stage!).
 */
public class BoardThumbView extends View {
    private final ProjectModel.Project project;
    private Bitmap cachedThumb;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

    public BoardThumbView(Context ctx, ProjectModel.Project project) {
        super(ctx);
        this.project = project;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0 && h > 0 && project != null) {
            int bw = Math.min(360, Math.max(160, w));
            int bh = Math.max(90, Math.round(bw * (h / (float) w)));
            Bitmap bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            BoardRenderer r = new BoardRenderer(getContext());
            float previewT = Math.min(project.durationSec * 0.32f, 4.2f);
            ProjectModel.CameraState cam = project.evaluateCamera(previewT);
            r.renderFrame(c, bw, bh, project, cam, previewT, null, false, true);
            r.releaseMediaCaches();
            cachedThumb = bmp;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (cachedThumb != null && !cachedThumb.isRecycled()) {
            canvas.drawBitmap(cachedThumb, null, new RectF(0, 0, getWidth(), getHeight()), paint);
        } else {
            canvas.drawColor(0xFF141820);
        }
    }
}
