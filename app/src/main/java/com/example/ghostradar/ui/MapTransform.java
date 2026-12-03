package com.example.ghostradar.ui;

import com.example.ghostradar.domain.geo.LatLon;
import com.example.ghostradar.domain.geo.MapProjection;
import com.example.ghostradar.domain.geo.PlayArea;

import java.util.List;

/**
 * Transformation des mètres ENU vers les pixels de la carte, sans dépendance
 * Android.
 *
 * <p>Le polygone extérieur est ajusté à la vue avec une marge uniforme :
 * l'échelle est la même sur les deux axes et le contenu reste centré. L'axe
 * {@code y} est inversé pour que le nord soit en haut. Les zones qui
 * dépassent du polygone extérieur sont rognées par la vue, pas par la
 * transformation.</p>
 */
public final class MapTransform {

    private final float scalePxPerM;
    private final float minXM;
    private final float minYM;
    private final float offsetXPx;
    private final float offsetYPx;
    private final float heightPx;

    private MapTransform(float scalePxPerM, float minXM, float minYM,
                         float offsetXPx, float offsetYPx, float heightPx) {
        this.scalePxPerM = scalePxPerM;
        this.minXM = minXM;
        this.minYM = minYM;
        this.offsetXPx = offsetXPx;
        this.offsetYPx = offsetYPx;
        this.heightPx = heightPx;
    }

    /**
     * Ajuste le polygone extérieur de la zone jouable dans la vue.
     *
     * @param projection projection ENU de la zone
     * @param playArea   zone jouable à cadrer
     * @param widthPx    largeur de la vue en pixels, strictement positive
     * @param heightPx   hauteur de la vue en pixels, strictement positive
     * @param paddingPx  marge uniforme en pixels, positive ou nulle
     * @throws IllegalArgumentException si un argument est invalide ou si la
     *         marge laisse une surface utile nulle
     */
    public static MapTransform fit(MapProjection projection, PlayArea playArea,
                                   float widthPx, float heightPx, float paddingPx) {
        if (projection == null) {
            throw new IllegalArgumentException("projection must not be null");
        }
        if (playArea == null) {
            throw new IllegalArgumentException("playArea must not be null");
        }
        if (!Float.isFinite(widthPx) || widthPx <= 0f) {
            throw new IllegalArgumentException("widthPx must be finite and positive");
        }
        if (!Float.isFinite(heightPx) || heightPx <= 0f) {
            throw new IllegalArgumentException("heightPx must be finite and positive");
        }
        if (!Float.isFinite(paddingPx) || paddingPx < 0f) {
            throw new IllegalArgumentException("paddingPx must be finite and non-negative");
        }
        float usableWidth = widthPx - 2f * paddingPx;
        float usableHeight = heightPx - 2f * paddingPx;
        if (usableWidth <= 0f || usableHeight <= 0f) {
            throw new IllegalArgumentException("paddingPx leaves no usable surface");
        }

        List<LatLon> vertices = playArea.getOuterPolygon().getVertices();
        double minXM = Double.POSITIVE_INFINITY;
        double maxXM = Double.NEGATIVE_INFINITY;
        double minYM = Double.POSITIVE_INFINITY;
        double maxYM = Double.NEGATIVE_INFINITY;
        for (LatLon vertex : vertices) {
            MapProjection.MapPoint point = projection.project(vertex);
            minXM = Math.min(minXM, point.getXM());
            maxXM = Math.max(maxXM, point.getXM());
            minYM = Math.min(minYM, point.getYM());
            maxYM = Math.max(maxYM, point.getYM());
        }

        double spanXM = maxXM - minXM;
        double spanYM = maxYM - minYM;
        if (spanXM <= 0.0 || spanYM <= 0.0) {
            throw new IllegalArgumentException("playArea has no usable extent");
        }

        float scale = (float) Math.min(usableWidth / spanXM, usableHeight / spanYM);
        float offsetX = (float) ((widthPx - spanXM * scale) / 2.0);
        float offsetY = (float) ((heightPx - spanYM * scale) / 2.0);
        return new MapTransform(scale, (float) minXM, (float) minYM,
                offsetX, offsetY, heightPx);
    }

    /**
     * @return échelle commune aux deux axes, en pixels par mètre
     */
    public float getScalePxPerM() {
        return scalePxPerM;
    }

    /**
     * Convertit une coordonnée ENU est en pixels.
     *
     * @throws IllegalArgumentException si la coordonnée n'est pas finie
     */
    public float toScreenX(double xM) {
        if (!Double.isFinite(xM)) {
            throw new IllegalArgumentException("xM must be finite");
        }
        return offsetXPx + (float) ((xM - minXM) * scalePxPerM);
    }

    /**
     * Convertit une coordonnée ENU nord en pixels, avec le nord en haut.
     *
     * @throws IllegalArgumentException si la coordonnée n'est pas finie
     */
    public float toScreenY(double yM) {
        if (!Double.isFinite(yM)) {
            throw new IllegalArgumentException("yM must be finite");
        }
        return heightPx - offsetYPx - (float) ((yM - minYM) * scalePxPerM);
    }

    /**
     * Convertit une distance en mètres en rayon en pixels.
     *
     * @throws IllegalArgumentException si le rayon est négatif ou non fini
     */
    public float toScreenRadius(double radiusM) {
        if (!Double.isFinite(radiusM) || radiusM < 0.0) {
            throw new IllegalArgumentException("radiusM must be finite and non-negative");
        }
        return (float) (radiusM * scalePxPerM);
    }
}
