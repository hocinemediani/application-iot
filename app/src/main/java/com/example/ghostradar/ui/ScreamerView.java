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
 * Overlay plein écran du Screamer : visage de fantôme stylisé, parasites
 * rouges et texte « ANOMALIE DÉTECTÉE ».
 *
 * <p>Le dessin est entièrement vectoriel : aucun asset binaire n'est requis.
 * La pulsation et les bandes parasites sont animées par un {@link Runnable}
 * interne ; la durée du Screamer reste pilotée par {@code GameSession}.</p>
 */
public final class ScreamerView extends View {

    private static final int FRAME_INTERVAL_MS = 16;

    private final Paint backgroundPaint = new Paint();
    private final Paint ghostPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint featurePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glitchPaint = new Paint();
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF ghostRect = new RectF();
    private final RectF featureRect = new RectF();

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            tick();
        }
    };

    private boolean running;
    private long startMs;

    public ScreamerView(Context context, AttributeSet attrs) {
        super(context, attrs);
        backgroundPaint.setColor(ScreamerStyle.BACKGROUND_ARGB);
        ghostPaint.setColor(ScreamerStyle.GHOST_ARGB);
        featurePaint.setColor(ScreamerStyle.FEATURE_ARGB);
        glitchPaint.setColor(ScreamerStyle.GLITCH_ARGB);
        textPaint.setColor(ScreamerStyle.TEXT_ARGB);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setFakeBoldText(true);
        textPaint.setTextSize(spToPx(ScreamerStyle.TEXT_SIZE_SP));
        textPaint.setShadowLayer(dpToPx(6), 0f, 0f, ScreamerStyle.TEXT_ARGB);
        setWillNotDraw(false);
    }

    /** Démarre l'animation et la pulsation du visage. */
    public void start() {
        removeCallbacks(tick);
        running = true;
        startMs = SystemClock.uptimeMillis();
        invalidate();
        postDelayed(tick, FRAME_INTERVAL_MS);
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
        postDelayed(tick, FRAME_INTERVAL_MS);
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
        drawGlitchBands(canvas, width, height, elapsedMs);

        float pulse = pulseScale(elapsedMs);
        canvas.save();
        canvas.scale(pulse, pulse, width / 2f, height / 2f);
        drawGhost(canvas, width, height);
        canvas.restore();

        drawAlert(canvas, width, height);
    }

    private void drawGlitchBands(Canvas canvas, int width, int height, long elapsedMs) {
        float bandHeight = dpToPx(ScreamerStyle.GLITCH_BAND_HEIGHT_DP);
        float available = Math.max(0f, height - bandHeight);
        long frame = elapsedMs / FRAME_INTERVAL_MS;
        for (int i = 0; i < ScreamerStyle.GLITCH_BAND_COUNT; i++) {
            float ratio = ((i * 37L + frame * 13L) % 100L) / 100f;
            float top = available * ratio;
            canvas.drawRect(0f, top, width, top + bandHeight, glitchPaint);
        }
    }

    private void drawGhost(Canvas canvas, int width, int height) {
        float ghostWidth = width * ScreamerStyle.GHOST_WIDTH_RATIO;
        float ghostHeight = height * ScreamerStyle.GHOST_HEIGHT_RATIO;
        float left = (width - ghostWidth) / 2f;
        float top = height * ScreamerStyle.GHOST_TOP_RATIO;
        ghostRect.set(left, top, left + ghostWidth, top + ghostHeight);
        canvas.drawRoundRect(ghostRect, ghostWidth / 2f, ghostWidth / 2f, ghostPaint);

        float eyeRadius = ghostWidth * ScreamerStyle.EYE_RADIUS_RATIO;
        float eyeOffsetX = ghostWidth * ScreamerStyle.EYE_X_OFFSET_RATIO;
        float eyeY = top + ghostHeight * ScreamerStyle.EYE_Y_OFFSET_RATIO;
        float centerX = width / 2f;
        canvas.drawCircle(centerX - eyeOffsetX, eyeY, eyeRadius, featurePaint);
        canvas.drawCircle(centerX + eyeOffsetX, eyeY, eyeRadius, featurePaint);

        float mouthWidth = ghostWidth * ScreamerStyle.MOUTH_WIDTH_RATIO;
        float mouthHeight = ghostHeight * ScreamerStyle.MOUTH_HEIGHT_RATIO;
        float mouthY = top + ghostHeight * ScreamerStyle.MOUTH_Y_OFFSET_RATIO;
        featureRect.set(
                centerX - mouthWidth / 2f, mouthY - mouthHeight / 2f,
                centerX + mouthWidth / 2f, mouthY + mouthHeight / 2f);
        canvas.drawOval(featureRect, featurePaint);
    }

    private void drawAlert(Canvas canvas, int width, int height) {
        float baseline = height - dpToPx(ScreamerStyle.TEXT_MARGIN_DP);
        canvas.drawText(getContext().getString(R.string.screamer_alert),
                width / 2f, baseline, textPaint);
    }

    private float pulseScale(long elapsedMs) {
        double phase = (elapsedMs % ScreamerStyle.PULSE_PERIOD_MS)
                / (double) ScreamerStyle.PULSE_PERIOD_MS;
        float wave = (float) (0.5 - 0.5 * Math.cos(2.0 * Math.PI * phase));
        return ScreamerStyle.PULSE_MIN_SCALE
                + (ScreamerStyle.PULSE_MAX_SCALE - ScreamerStyle.PULSE_MIN_SCALE) * wave;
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
