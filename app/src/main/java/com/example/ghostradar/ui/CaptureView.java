package com.example.ghostradar.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import com.example.ghostradar.R;

/**
 * Overlay plein écran du combat de capture.
 *
 * <p>Le réticule reste au centre ; le fantôme cible est décalé par l'erreur
 * de visée (force du fantôme + tilt du joueur). Le faisceau relie le bas de
 * l'écran à la cible, et la jauge du bas montre le temps de verrouillage
 * cumulé. Aucun asset binaire n'est requis.</p>
 */
public final class CaptureView extends View {

    private final Paint backgroundPaint = new Paint();
    private final Paint reticlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint targetPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint featurePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint beamPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progressBackgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint statusPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF targetRect = new RectF();
    private final RectF progressRect = new RectF();

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            tick();
        }
    };

    private boolean running;
    private long startMs;
    private float aimErrorDeg;
    private float progressRatio;
    private double progressS;
    private double requiredS;
    private double remainingS;
    private boolean locked;
    private boolean beamActive;
    private boolean hasTilt;

    public CaptureView(Context context, AttributeSet attrs) {
        super(context, attrs);
        backgroundPaint.setColor(CaptureStyle.BACKGROUND_ARGB);
        reticlePaint.setColor(CaptureStyle.RETICLE_ARGB);
        reticlePaint.setStyle(Paint.Style.STROKE);
        reticlePaint.setStrokeWidth(dpToPx(CaptureStyle.RETICLE_STROKE_DP));
        targetPaint.setColor(CaptureStyle.TARGET_ARGB);
        featurePaint.setColor(CaptureStyle.BACKGROUND_ARGB);
        beamPaint.setStyle(Paint.Style.STROKE);
        beamPaint.setStrokeWidth(dpToPx(4));
        beamPaint.setStrokeCap(Paint.Cap.ROUND);
        progressBackgroundPaint.setColor(CaptureStyle.PROGRESS_BACKGROUND_ARGB);
        progressPaint.setColor(CaptureStyle.PROGRESS_ARGB);
        textPaint.setColor(CaptureStyle.TEXT_ARGB);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(spToPx(CaptureStyle.TEXT_SIZE_SP));
        titlePaint.setColor(CaptureStyle.RETICLE_ARGB);
        titlePaint.setTextAlign(Paint.Align.CENTER);
        titlePaint.setFakeBoldText(true);
        titlePaint.setTextSize(spToPx(CaptureStyle.TITLE_SIZE_SP));
        statusPaint.setTextAlign(Paint.Align.CENTER);
        statusPaint.setFakeBoldText(true);
        statusPaint.setTextSize(spToPx(CaptureStyle.TEXT_SIZE_SP));
        setWillNotDraw(false);
    }

    /** Met à jour l'état affiché par l'overlay. */
    public void update(float aimErrorDeg, boolean locked, boolean beamActive,
                       boolean hasTilt, double progressS, double requiredS,
                       float progressRatio, double remainingS) {
        this.aimErrorDeg = aimErrorDeg;
        this.locked = locked;
        this.beamActive = beamActive;
        this.hasTilt = hasTilt;
        this.progressS = progressS;
        this.requiredS = requiredS;
        this.progressRatio = Math.max(0f, Math.min(1f, progressRatio));
        this.remainingS = remainingS;
        invalidate();
    }

    /** Démarre l'animation de pulsation de la cible. */
    public void start() {
        removeCallbacks(tick);
        running = true;
        startMs = SystemClock.uptimeMillis();
        invalidate();
        postDelayed(tick, CaptureStyle.FRAME_INTERVAL_MS);
    }

    /** Arrête l'animation et libère les callbacks. */
    public void stop() {
        running = false;
        removeCallbacks(tick);
        invalidate();
    }

    private void tick() {
        if (!running) {
            return;
        }
        invalidate();
        postDelayed(tick, CaptureStyle.FRAME_INTERVAL_MS);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }

        canvas.drawRect(0f, 0f, width, height, backgroundPaint);

        long elapsedMs = running ? SystemClock.uptimeMillis() - startMs : 0L;
        float pulse = 1.0f + 0.04f * (float) Math.sin(
                2.0 * Math.PI * (elapsedMs % CaptureStyle.PULSE_PERIOD_MS)
                        / CaptureStyle.PULSE_PERIOD_MS);
        float centerX = width / 2f;
        float centerY = height * 0.42f;
        float targetRadius = dpToPx(CaptureStyle.TARGET_RADIUS_DP) * pulse;
        float maxOffset = Math.max(0f, Math.min(
                dpToPx(CaptureStyle.TARGET_OFFSET_MAX_DP),
                centerX - targetRadius - dpToPx(8)));
        float offsetPx = Math.max(-maxOffset, Math.min(maxOffset,
                aimErrorDeg * dpToPx(CaptureStyle.TARGET_OFFSET_DP_PER_DEG)));
        float targetX = centerX + offsetPx;

        if (beamActive) {
            beamPaint.setColor(locked
                    ? CaptureStyle.BEAM_LOCKED_ARGB
                    : CaptureStyle.BEAM_UNLOCKED_ARGB);
            canvas.drawLine(centerX, height, targetX, centerY, beamPaint);
        }

        drawTarget(canvas, targetX, centerY, targetRadius);
        drawReticle(canvas, centerX, centerY);
        drawTexts(canvas, width, height, centerX, centerY);
        drawProgress(canvas, width, height);
    }

    private void drawTarget(Canvas canvas, float centerX, float centerY, float radius) {
        targetRect.set(centerX - radius, centerY - radius * 1.15f,
                centerX + radius, centerY + radius * 1.15f);
        canvas.drawRoundRect(targetRect, radius, radius, targetPaint);

        float eyeRadius = radius * 0.18f;
        float eyeOffset = radius * 0.36f;
        canvas.drawCircle(centerX - eyeOffset, centerY - radius * 0.2f,
                eyeRadius, featurePaint);
        canvas.drawCircle(centerX + eyeOffset, centerY - radius * 0.2f,
                eyeRadius, featurePaint);
    }

    private void drawReticle(Canvas canvas, float centerX, float centerY) {
        float radius = dpToPx(CaptureStyle.RETICLE_RADIUS_DP);
        reticlePaint.setColor(locked ? CaptureStyle.LOCKED_ARGB : CaptureStyle.RETICLE_ARGB);
        canvas.drawCircle(centerX, centerY, radius, reticlePaint);
        canvas.drawLine(centerX - radius, centerY, centerX + radius, centerY, reticlePaint);
        canvas.drawLine(centerX, centerY - radius, centerX, centerY + radius, reticlePaint);
    }

    private void drawTexts(Canvas canvas, int width, int height,
                           float centerX, float centerY) {
        float titleBaseline = dpToPx(CaptureStyle.TEXT_MARGIN_DP)
                + titlePaint.getTextSize();
        canvas.drawText(getContext().getString(R.string.capture_title),
                centerX, titleBaseline, titlePaint);

        String status;
        int statusColor;
        if (!hasTilt) {
            status = getContext().getString(R.string.capture_no_tilt);
            statusColor = CaptureStyle.WARNING_ARGB;
        } else if (!beamActive) {
            status = getContext().getString(R.string.capture_beam_inactive);
            statusColor = CaptureStyle.TEXT_ARGB;
        } else if (locked) {
            status = getContext().getString(R.string.capture_locked);
            statusColor = CaptureStyle.LOCKED_ARGB;
        } else {
            status = getContext().getString(R.string.capture_unlocked);
            statusColor = CaptureStyle.TARGET_ARGB;
        }
        statusPaint.setColor(statusColor);
        float statusBaseline = centerY + dpToPx(CaptureStyle.RETICLE_RADIUS_DP)
                + dpToPx(32);
        canvas.drawText(status, centerX, statusBaseline, statusPaint);
    }

    private void drawProgress(Canvas canvas, int width, int height) {
        float barWidth = width * CaptureStyle.PROGRESS_WIDTH_RATIO;
        float barHeight = dpToPx(CaptureStyle.PROGRESS_HEIGHT_DP);
        float left = (width - barWidth) / 2f;
        float top = height - dpToPx(CaptureStyle.PROGRESS_BOTTOM_MARGIN_DP);
        float radius = barHeight / 2f;

        progressRect.set(left, top, left + barWidth, top + barHeight);
        canvas.drawRoundRect(progressRect, radius, radius, progressBackgroundPaint);
        if (progressRatio > 0f) {
            progressRect.set(left, top, left + barWidth * progressRatio, top + barHeight);
            canvas.drawRoundRect(progressRect, radius, radius, progressPaint);
        }

        String progressText = getContext().getString(
                R.string.capture_progress, progressS, requiredS);
        canvas.drawText(progressText, width / 2f, top - dpToPx(8), textPaint);

        String remainingText = getContext().getString(
                R.string.capture_remaining, remainingS);
        textPaint.setColor(remainingS <= 5.0
                ? CaptureStyle.WARNING_ARGB
                : CaptureStyle.TEXT_ARGB);
        canvas.drawText(remainingText, width / 2f,
                top + barHeight + dpToPx(22), textPaint);
        textPaint.setColor(CaptureStyle.TEXT_ARGB);
    }

    private float dpToPx(float dp) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics());
    }

    private float spToPx(float sp) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP, sp, getResources().getDisplayMetrics());
    }
}
