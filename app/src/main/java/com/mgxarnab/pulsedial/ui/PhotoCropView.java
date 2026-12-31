package com.mgxarnab.pulsedial.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public class PhotoCropView extends View {

    private final Matrix drawMatrix = new Matrix();
    private final float[] matrixVals = new float[9];
    private final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private Bitmap sourceBitmap;
    private ScaleGestureDetector scaleDetector;
    private float minScale = 1f;
    private float maxScale = 6f;
    private float lastTouchX = 0f;
    private float lastTouchY = 0f;
    private boolean isInteracting = false;

    public PhotoCropView(Context context) {
        super(context);
        init(context);
    }

    public PhotoCropView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public PhotoCropView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        gridPaint.setColor(Color.parseColor("#66FFFFFF"));
        gridPaint.setStrokeWidth(1.5f);

        scaleDetector = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(@NonNull ScaleGestureDetector detector) {
                if (sourceBitmap == null) return false;
                float currentScale = getCurrentScale();
                float targetScale = currentScale * detector.getScaleFactor();
                float clampedFactor = Math.max(minScale, Math.min(maxScale, targetScale)) / currentScale;
                drawMatrix.postScale(clampedFactor, clampedFactor, detector.getFocusX(), detector.getFocusY());
                constrainTranslation();
                invalidate();
                return true;
            }
        });
    }

    public void setImageBitmap(@Nullable Bitmap bitmap) {
        this.sourceBitmap = bitmap;
        fitCenterCrop();
        invalidate();
    }

    public boolean hasBitmap() {
        return sourceBitmap != null && !sourceBitmap.isRecycled();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        fitCenterCrop();
    }

    private void fitCenterCrop() {
        if (sourceBitmap == null || getWidth() <= 0 || getHeight() <= 0) return;
        float vw = getWidth();
        float vh = getHeight();
        float bw = sourceBitmap.getWidth();
        float bh = sourceBitmap.getHeight();

        float scale = Math.max(vw / bw, vh / bh);
        minScale = scale;
        maxScale = scale * 4.5f;

        drawMatrix.reset();
        drawMatrix.postScale(scale, scale);
        float dx = (vw - bw * scale) * 0.5f;
        float dy = (vh - bh * scale) * 0.5f;
        drawMatrix.postTranslate(dx, dy);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        if (sourceBitmap == null || sourceBitmap.isRecycled()) return;
        canvas.drawBitmap(sourceBitmap, drawMatrix, bitmapPaint);

        if (isInteracting) {
            float w = getWidth();
            float h = getHeight();
            canvas.drawLine(w / 3f, 0f, w / 3f, h, gridPaint);
            canvas.drawLine(2f * w / 3f, 0f, 2f * w / 3f, h, gridPaint);
            canvas.drawLine(0f, h / 3f, w, h / 3f, gridPaint);
            canvas.drawLine(0f, 2f * h / 3f, w, 2f * h / 3f, gridPaint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (sourceBitmap == null) return false;
        scaleDetector.onTouchEvent(event);
        int action = event.getActionMasked();

        switch (action) {
            case MotionEvent.ACTION_DOWN:
                isInteracting = true;
                lastTouchX = event.getX();
                lastTouchY = event.getY();
                getParent().requestDisallowInterceptTouchEvent(true);
                invalidate();
                return true;

            case MotionEvent.ACTION_MOVE:
                if (!scaleDetector.isInProgress() && event.getPointerCount() == 1) {
                    float dx = event.getX() - lastTouchX;
                    float dy = event.getY() - lastTouchY;
                    drawMatrix.postTranslate(dx, dy);
                    constrainTranslation();
                    invalidate();
                }
                lastTouchX = event.getX();
                lastTouchY = event.getY();
                return true;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                isInteracting = false;
                getParent().requestDisallowInterceptTouchEvent(false);
                invalidate();
                return true;
            default:
                return true;
        }
    }

    @Nullable
    public Bitmap exportCroppedBitmap(int targetWidth, int targetHeight) {
        if (sourceBitmap == null || sourceBitmap.isRecycled() || getWidth() <= 0 || getHeight() <= 0) {
            return null;
        }
        Bitmap out = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Matrix exportMatrix = new Matrix(drawMatrix);
        float vw = getWidth();
        float vh = getHeight();
        float uniformScale = Math.max(targetWidth / vw, targetHeight / vh);
        float offsetX = (targetWidth - vw * uniformScale) * 0.5f;
        float offsetY = (targetHeight - vh * uniformScale) * 0.5f;
        exportMatrix.postScale(uniformScale, uniformScale);
        exportMatrix.postTranslate(offsetX, offsetY);
        canvas.drawColor(Color.BLACK);
        canvas.drawBitmap(sourceBitmap, exportMatrix, bitmapPaint);
        return out;
    }

    private float getCurrentScale() {
        drawMatrix.getValues(matrixVals);
        return matrixVals[Matrix.MSCALE_X];
    }

    private void constrainTranslation() {
        if (sourceBitmap == null) return;
        drawMatrix.getValues(matrixVals);
        float scale = matrixVals[Matrix.MSCALE_X];
        float tx = matrixVals[Matrix.MTRANS_X];
        float ty = matrixVals[Matrix.MTRANS_Y];

        float contentW = sourceBitmap.getWidth() * scale;
        float contentH = sourceBitmap.getHeight() * scale;
        float vw = getWidth();
        float vh = getHeight();

        float minTx = vw - contentW;
        float minTy = vh - contentH;
        float clampedTx = Math.min(0f, Math.max(minTx, tx));
        float clampedTy = Math.min(0f, Math.max(minTy, ty));
        drawMatrix.postTranslate(clampedTx - tx, clampedTy - ty);
    }
}
