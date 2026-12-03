package com.example.ghostradar.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import com.example.ghostradar.domain.config.GameConfig;
import com.example.ghostradar.domain.geo.LatLon;

/**
 * Radar circulaire dessiné en Canvas : anneaux de portée, croix cardinale,
 * balayage animé, blip du fantôme et distance chiffrée.
 *
 * <p>La géométrie et le formatage sont délégués aux classes pures
 * {@link RadarGeometry}, {@link RadarFormatter} et
 * {@link RadarSweepController}. La vue ne fait que convertir les mètres en
 * pixels et dessiner. Son branchement à {@code MainActivity} attend une
 * {@code PlayArea} réelle issue de la cartographie.</p>
 */
public final class RadarView extends View {

    private final Paint backgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint crossPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sweepPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blipPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RadarSweepController sweepController =
            new RadarSweepController(RadarStyle.SWEEP_PERIOD_MS);

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!ticking) {
                return;
            }
            long now = SystemClock.uptimeMillis();
            long deltaMs = Math.max(0L, now - lastTickMs);
            lastTickMs = now;
            sweepController.advance(deltaMs);
            invalidate();
            postDelayed(this, RadarStyle.SWEEP_REFRESH_MS);
        }
    };

    private boolean ticking;
    private long lastTickMs;
    private double rangeM = 100.0;
    private double earthRadiusM = 6_371_000.0;
    private boolean showDistance = true;
    private RadarGeometry.RadarContact contact;

    public RadarView(Context context, AttributeSet attrs) {
        super(context, attrs);
        backgroundPaint.setStyle(Paint.Style.FILL);
        backgroundPaint.setColor(RadarStyle.BACKGROUND_ARGB);

        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(dpToPx(RadarStyle.RING_STROKE_DP));
        ringPaint.setColor(RadarStyle.RING_COLOR_ARGB);

        crossPaint.setStyle(Paint.Style.STROKE);
        crossPaint.setStrokeWidth(dpToPx(RadarStyle.CROSS_STROKE_DP));
        crossPaint.setColor(RadarStyle.CROSS_COLOR_ARGB);

        sweepPaint.setStyle(Paint.Style.STROKE);
        sweepPaint.setStrokeWidth(dpToPx(RadarStyle.SWEEP_STROKE_DP));
        sweepPaint.setColor(RadarStyle.SWEEP_COLOR_ARGB);

        blipPaint.setStyle(Paint.Style.FILL);
        blipPaint.setColor(RadarStyle.BLIP_COLOR_ARGB);

        textPaint.setColor(RadarStyle.TEXT_COLOR_ARGB);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(spToPx(RadarStyle.TEXT_SIZE_SP));

        setWillNotDraw(false);
    }

    /**
     * Applique la portée, le rayon terrestre et l'affichage de la distance.
     */
    public void configure(GameConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("config must not be null");
        }
        rangeM = config.getRadarRangeM();
        earthRadiusM = config.getEarthRadiusM();
        showDistance = config.isRadarShowDistance();
        invalidate();
    }

    /**
     * Met à jour la cible et l'orientation du radar.
     *
     * @param player     position du joueur
     * @param ghost      position du fantôme, ou {@code null} pour effacer
     * @param headingDeg cap du téléphone (0 = nord, sens horaire)
     */
    public void update(LatLon player, LatLon ghost, double headingDeg) {
        if (ghost == null) {
            clearTarget();
            return;
        }
        contact = RadarGeometry.compute(player, ghost, headingDeg, rangeM, earthRadiusM);
        invalidate();
    }

    /**
     * Retire le blip et la distance, sans arrêter le balayage.
     */
    public void clearTarget() {
        contact = null;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        float textHeight = textPaint.getFontMetrics().descent
                - textPaint.getFontMetrics().ascent;
        int width = (int) dpToPx(RadarStyle.DIAMETER_DP);
        int height = (int) (dpToPx(RadarStyle.DIAMETER_DP)
                + dpToPx(RadarStyle.TEXT_GAP_DP)
                + textHeight);
        setMeasuredDimension(
                resolveSize(width, widthMeasureSpec),
                resolveSize(height, heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        float textHeight = textPaint.getFontMetrics().descent
                - textPaint.getFontMetrics().ascent;
        float circleDiameter = Math.min(getWidth(),
                getHeight() - dpToPx(RadarStyle.TEXT_GAP_DP) - textHeight);
        if (circleDiameter <= 0f) {
            return;
        }
        float radius = circleDiameter / 2f - dpToPx(RadarStyle.RING_STROKE_DP);
        float centerX = getWidth() / 2f;
        float centerY = circleDiameter / 2f;

        canvas.drawCircle(centerX, centerY, circleDiameter / 2f, backgroundPaint);

        for (int ring = 1; ring <= RadarStyle.RING_COUNT; ring++) {
            float ringRadius = radius * ring / RadarStyle.RING_COUNT;
            canvas.drawCircle(centerX, centerY, ringRadius, ringPaint);
        }

        canvas.drawLine(centerX - radius, centerY, centerX + radius, centerY, crossPaint);
        canvas.drawLine(centerX, centerY - radius, centerX, centerY + radius, crossPaint);

        double sweepRad = Math.toRadians(sweepController.getAngleDeg() - 90.0);
        float sweepEndX = centerX + (float) (Math.cos(sweepRad) * radius);
        float sweepEndY = centerY + (float) (Math.sin(sweepRad) * radius);
        canvas.drawLine(centerX, centerY, sweepEndX, sweepEndY, sweepPaint);

        if (contact != null && contact.isInRange()) {
            float blipX = centerX + (float) (contact.getNormalizedX() * radius);
            float blipY = centerY - (float) (contact.getNormalizedY() * radius);
            canvas.drawCircle(blipX, blipY,
                    dpToPx(RadarStyle.BLIP_RADIUS_DP), blipPaint);
        }

        if (contact != null) {
            String label = RadarFormatter.formatDistance(
                    contact.getDistanceM(), rangeM, showDistance);
            float baseline = circleDiameter + dpToPx(RadarStyle.TEXT_GAP_DP)
                    - textPaint.getFontMetrics().ascent;
            canvas.drawText(label, centerX, baseline, textPaint);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (getVisibility() == VISIBLE && getWindowVisibility() == VISIBLE) {
            startTicking();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        stopTicking();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility == VISIBLE && isAttachedToWindow()) {
            startTicking();
        } else {
            stopTicking();
        }
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE && getVisibility() == VISIBLE
                && isAttachedToWindow()) {
            startTicking();
        } else {
            stopTicking();
        }
    }

    private void startTicking() {
        if (ticking) {
            return;
        }
        ticking = true;
        lastTickMs = SystemClock.uptimeMillis();
        postDelayed(tick, RadarStyle.SWEEP_REFRESH_MS);
    }

    private void stopTicking() {
        ticking = false;
        removeCallbacks(tick);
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
