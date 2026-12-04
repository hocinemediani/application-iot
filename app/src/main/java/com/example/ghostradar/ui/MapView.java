package com.example.ghostradar.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import com.example.ghostradar.domain.geo.GeoMath;
import com.example.ghostradar.domain.geo.GeoPolygon;
import com.example.ghostradar.domain.geo.HauntedZone;
import com.example.ghostradar.domain.geo.LatLon;
import com.example.ghostradar.domain.geo.MapProjection;
import com.example.ghostradar.domain.geo.PlayArea;
import com.example.ghostradar.domain.item.EctoplasmMine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Carte 2D dessinée en Canvas : périmètre jouable, obstacles, zones hantées,
 * joueur et mines.
 *
 * <p>La projection ENU et le cadrage sont délégués à {@link MapProjection} et
 * {@link MapTransform}. La carte est statique, orientée nord en haut et
 * ajustée au polygone extérieur. La mine déclenchée qui a provoqué le stun en
 * cours est entourée d'un halo orange. Le branchement à {@code MainActivity}
 * est effectué ; tant qu'aucune {@code PlayArea} réelle n'est disponible,
 * l'overlay affiche son état vide.</p>
 */
public final class MapView extends View {

    private final Paint outerFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint outerStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint obstacleFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint obstacleStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint zoneFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint zoneStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint playerFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint playerOutlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mineFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mineStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mineHaloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    private PlayArea playArea;
    private MapProjection projection;
    private MapTransform transform;
    private List<HauntedZone> zones = Collections.emptyList();
    private List<EctoplasmMine.PlacedMine> mines = Collections.emptyList();
    private LatLon player;
    private Double headingDeg;

    public MapView(Context context, AttributeSet attrs) {
        super(context, attrs);
        configureFill(outerFillPaint, MapStyle.OUTER_FILL_ARGB);
        configureStroke(outerStrokePaint, MapStyle.OUTER_STROKE_ARGB,
                MapStyle.OUTER_STROKE_DP);
        configureFill(obstacleFillPaint, MapStyle.OBSTACLE_FILL_ARGB);
        configureStroke(obstacleStrokePaint, MapStyle.OBSTACLE_STROKE_ARGB,
                MapStyle.OBSTACLE_STROKE_DP);
        configureFill(zoneFillPaint, MapStyle.ZONE_FILL_ARGB);
        configureStroke(zoneStrokePaint, MapStyle.ZONE_STROKE_ARGB,
                MapStyle.ZONE_STROKE_DP);
        configureFill(playerFillPaint, MapStyle.PLAYER_FILL_ARGB);
        configureFill(playerOutlinePaint, MapStyle.PLAYER_STROKE_ARGB);
        configureFill(mineFillPaint, MapStyle.MINE_FILL_ARGB);
        configureStroke(mineStrokePaint, MapStyle.MINE_STROKE_ARGB,
                MapStyle.MINE_STROKE_DP);
        configureStroke(mineHaloPaint, MapStyle.MINE_STUN_HALO_ARGB,
                MapStyle.MINE_STUN_HALO_STROKE_DP);
        setWillNotDraw(false);
    }

    /**
     * Définit la zone jouable à afficher.
     *
     * @throws IllegalArgumentException si {@code playArea} est nul
     */
    public void setPlayArea(PlayArea playArea) {
        if (playArea == null) {
            throw new IllegalArgumentException("playArea must not be null");
        }
        this.playArea = playArea;
        this.projection = new MapProjection(playArea);
        this.transform = null;
        invalidate();
    }

    /**
     * Remplace les zones hantées affichées.
     *
     * @throws IllegalArgumentException si la liste ou un élément est nul
     */
    public void setHauntedZones(List<HauntedZone> zones) {
        if (zones == null) {
            throw new IllegalArgumentException("zones must not be null");
        }
        List<HauntedZone> copy = new ArrayList<>(zones.size());
        for (HauntedZone zone : zones) {
            if (zone == null) {
                throw new IllegalArgumentException("zones must not contain null");
            }
            copy.add(zone);
        }
        this.zones = Collections.unmodifiableList(copy);
        invalidate();
    }

    /**
     * Remplace les mines affichées (en pratique {@code getVisibleMines}).
     *
     * @throws IllegalArgumentException si la liste ou un élément est nul
     */
    public void setMines(List<EctoplasmMine.PlacedMine> mines) {
        if (mines == null) {
            throw new IllegalArgumentException("mines must not be null");
        }
        List<EctoplasmMine.PlacedMine> copy = new ArrayList<>(mines.size());
        for (EctoplasmMine.PlacedMine mine : mines) {
            if (mine == null) {
                throw new IllegalArgumentException("mines must not contain null");
            }
            copy.add(mine);
        }
        this.mines = Collections.unmodifiableList(copy);
        invalidate();
    }

    /**
     * Met à jour la position du joueur et, si disponible, son cap.
     *
     * @param player     position du joueur, ou {@code null} pour l'effacer
     * @param headingDeg cap en degrés (0 = nord, sens horaire), ou {@code null}
     */
    public void setPlayer(LatLon player, Double headingDeg) {
        if (headingDeg != null && !Double.isFinite(headingDeg)) {
            throw new IllegalArgumentException("headingDeg must be finite or null");
        }
        this.player = player;
        this.headingDeg = headingDeg == null
                ? null
                : GeoMath.normalizeAngleDegrees(headingDeg);
        invalidate();
    }

    /**
     * Retire le marqueur joueur.
     */
    public void clearPlayer() {
        player = null;
        headingDeg = null;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int defaultSize = (int) dpToPx(MapStyle.DEFAULT_SIZE_DP);
        setMeasuredDimension(
                resolveSize(defaultSize, widthMeasureSpec),
                resolveSize(defaultSize, heightMeasureSpec));
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        transform = null;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(MapStyle.BACKGROUND_ARGB);
        if (playArea == null || projection == null) {
            return;
        }
        MapTransform currentTransform = currentTransform();
        if (currentTransform == null) {
            return;
        }

        drawPolygon(canvas, playArea.getOuterPolygon(),
                outerFillPaint, outerStrokePaint, currentTransform);
        for (HauntedZone zone : zones) {
            drawZone(canvas, zone, currentTransform);
        }
        for (GeoPolygon obstacle : playArea.getObstacles()) {
            drawPolygon(canvas, obstacle, obstacleFillPaint,
                    obstacleStrokePaint, currentTransform);
        }
        for (EctoplasmMine.PlacedMine mine : mines) {
            drawMine(canvas, mine, currentTransform);
        }
        if (player != null) {
            drawPlayer(canvas, currentTransform);
        }
    }

    private MapTransform currentTransform() {
        if (transform != null) {
            return transform;
        }
        float padding = dpToPx(MapStyle.PADDING_DP);
        if (getWidth() <= 2f * padding || getHeight() <= 2f * padding) {
            return null;
        }
        transform = MapTransform.fit(projection, playArea,
                getWidth(), getHeight(), padding);
        return transform;
    }

    private void drawPolygon(Canvas canvas, GeoPolygon polygon,
                             Paint fillPaint, Paint strokePaint,
                             MapTransform currentTransform) {
        path.reset();
        List<LatLon> vertices = polygon.getVertices();
        for (int i = 0; i < vertices.size(); i++) {
            MapProjection.MapPoint point = projection.project(vertices.get(i));
            float x = currentTransform.toScreenX(point.getXM());
            float y = currentTransform.toScreenY(point.getYM());
            if (i == 0) {
                path.moveTo(x, y);
            } else {
                path.lineTo(x, y);
            }
        }
        path.close();
        canvas.drawPath(path, fillPaint);
        canvas.drawPath(path, strokePaint);
    }

    private void drawZone(Canvas canvas, HauntedZone zone,
                          MapTransform currentTransform) {
        if (!zone.isCircle()) {
            drawPolygon(canvas, zone.getPolygon(), zoneFillPaint,
                    zoneStrokePaint, currentTransform);
            return;
        }
        MapProjection.MapPoint center = projection.project(zone.getCenter());
        float x = currentTransform.toScreenX(center.getXM());
        float y = currentTransform.toScreenY(center.getYM());
        float radius = currentTransform.toScreenRadius(zone.getRadiusM());
        canvas.drawCircle(x, y, radius, zoneFillPaint);
        canvas.drawCircle(x, y, radius, zoneStrokePaint);
    }

    private void drawMine(Canvas canvas, EctoplasmMine.PlacedMine mine,
                          MapTransform currentTransform) {
        MapProjection.MapPoint point = projection.project(mine.getPosition());
        float x = currentTransform.toScreenX(point.getXM());
        float y = currentTransform.toScreenY(point.getYM());
        if (mine.isTriggered()) {
            canvas.drawCircle(x, y,
                    dpToPx(MapStyle.MINE_STUN_HALO_RADIUS_DP), mineHaloPaint);
        }
        float radius = dpToPx(MapStyle.MINE_RADIUS_DP);
        canvas.drawCircle(x, y, radius, mineFillPaint);
        canvas.drawCircle(x, y, radius, mineStrokePaint);
    }

    private void drawPlayer(Canvas canvas, MapTransform currentTransform) {
        MapProjection.MapPoint point = projection.project(player);
        float x = currentTransform.toScreenX(point.getXM());
        float y = currentTransform.toScreenY(point.getYM());
        float radius = dpToPx(MapStyle.PLAYER_RADIUS_DP);
        canvas.drawCircle(x, y, radius + dpToPx(MapStyle.PLAYER_STROKE_DP),
                playerOutlinePaint);
        canvas.drawCircle(x, y, radius, playerFillPaint);

        if (headingDeg != null) {
            drawHeadingArrow(canvas, x, y);
        }
    }

    private void drawHeadingArrow(Canvas canvas, float x, float y) {
        float length = dpToPx(MapStyle.HEADING_ARROW_LENGTH_DP);
        float head = dpToPx(MapStyle.HEADING_ARROW_HEAD_DP);
        double headingRad = Math.toRadians(headingDeg);
        float dx = (float) Math.sin(headingRad);
        float dy = (float) -Math.cos(headingRad);
        float tipX = x + dx * length;
        float tipY = y + dy * length;
        float baseX = x + dx * (length - head);
        float baseY = y + dy * (length - head);
        float perpendicularX = -dy * head / 2f;
        float perpendicularY = dx * head / 2f;

        path.reset();
        path.moveTo(tipX, tipY);
        path.lineTo(baseX + perpendicularX, baseY + perpendicularY);
        path.lineTo(baseX - perpendicularX, baseY - perpendicularY);
        path.close();
        canvas.drawPath(path, playerFillPaint);
    }

    private void configureFill(Paint paint, int colorArgb) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(colorArgb);
    }

    private void configureStroke(Paint paint, int colorArgb, float widthDp) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dpToPx(widthDp));
        paint.setColor(colorArgb);
    }

    private float dpToPx(float dp) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics());
    }
}
