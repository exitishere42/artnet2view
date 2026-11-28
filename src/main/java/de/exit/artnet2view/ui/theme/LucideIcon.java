package de.exit.artnet2view.ui.theme;

import javafx.geometry.Pos;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

/**
 * Standard-compliant vector icons from the Lucide Icon Set (lucide.dev) based on JavaFX {@link SVGPath}.
 * Strictly adheres to the zero-emoji directive. Supports seamless scaling, colored rendering,
 * and 100% compatibility with both JDMX LucideIcon node syntax and static create() methods.
 */
public class LucideIcon extends StackPane {

    // Lucide Icon SVG Path Definitions (24x24 viewport)
    public static final String BOX = "M21 8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16Z M3.3 7l8.7 5 8.7-5 M12 22V12";
    public static final String LAYERS = "m12.83 2.18a2 2 0 0 0-1.66 0L2.6 6.08a1 1 0 0 0 0 1.83l8.58 3.91a2 2 0 0 0 1.66 0l8.58-3.9a1 1 0 0 0 0-1.83Z M2 12a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 12 M2 17a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 17";
    public static final String PLAY = "M5 3l14 9-14 9V3z";
    public static final String SQUARE = "M3 3h18v18H3z";
    public static final String REFRESH_CW = "M3 12a9 9 0 0 1 9-9 9.75 9.75 0 0 1 6.74 2.74L21 8 M21 3v5h-5 M21 12a9 9 0 0 1-9 9 9.75 9.75 0 0 1-6.74-2.74L3 16 M8 16H3v5";
    public static final String PLUS = "M12 5v14 M5 12h14";
    public static final String TRASH_2 = "M3 6h18 M19 6v14c0 1-1 2-2 2H7c-1 0-2-1-2-2V6 M8 6V4c0-1 1-2 2-2h4c1 0 2 1 2 2v2 M10 11v6 M14 11v6";
    public static final String SAVE = "M19 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11l5 5v11a2 2 0 0 1-2 2z M17 21v-8H7v8 M7 3v5h8";
    public static final String FOLDER = "M4 20h16a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.93a2 2 0 0 1-1.66-.9l-.82-1.2A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13c0 1.1.9 2 2 2Z";
    public static final String SETTINGS = "M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z";
    public static final String EYE = "M2 12s3-7 10-7 10 7 10 7-3 7-10 7-10-7-10-7Z M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6Z";
    public static final String SLIDERS = "M4 21v-7 M4 10V3 M12 21v-9 M12 8V3 M20 21v-5 M20 12V3 M1 14h6 M9 8h6 M17 16h6";
    public static final String MAXIMIZE = "M8 3H5a2 2 0 0 0-2 2v3m18 0V5a2 2 0 0 0-2-2h-3m0 18h3a2 2 0 0 0 2-2v-3M3 16v3a2 2 0 0 0 2 2h3";
    public static final String INFO = "M12 16v-4m0-4h.01M22 12A10 10 0 1 1 2 12a10 10 0 0 1 20 0Z";
    public static final String FILE_PEN = "M12 22h6a2 2 0 0 0 2-2V7l-5-5H6a2 2 0 0 0-2 2v10 M14 2v4a2 2 0 0 0 2 2h4 M2 15.5V19h3.5L13 11.5l-3.5-3.5L2 15.5z";
    public static final String ARROW_UP_CIRCLE = "M12 16V8 M8 12l4-4 4 4 M22 12A10 10 0 1 1 2 12a10 10 0 0 1 20 0z";
    public static final String LOG_OUT = "M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4 M16 17l5-5-5-5 M21 12H9";
    public static final String X = "M18 6 6 18 M6 6l12 12";
    public static final String EXTERNAL_LINK = "M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6 M15 3h6v6 M10 14 21 3";
    public static final String DOWNLOAD = "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4 M7 10l5 5 5-5 M12 15V3";

    private final SVGPath svgPath;
    private String name;
    private final double size;

    /**
     * Creates a new Lucide vector icon node.
     *
     * @param name  icon identifier (e.g. "search", "folder-open", "tag", "box", "sliders", "cable", "layers", "plus", "x")
     * @param size  pixel width and height
     * @param color stroke color
     */
    public LucideIcon(String name, double size, Color color) {
        this.name = name != null ? name.toLowerCase() : "circle";
        this.size = size;

        setAlignment(Pos.CENTER);
        setMinSize(size, size);
        setPrefSize(size, size);
        setMaxSize(size, size);

        this.svgPath = new SVGPath();
        svgPath.setStrokeLineCap(StrokeLineCap.ROUND);
        svgPath.setStrokeLineJoin(StrokeLineJoin.ROUND);

        updateSvg(color != null ? color : Color.WHITE);
        getChildren().add(svgPath);
    }

    public void setColor(Color color) {
        if (isFilledIcon(name)) {
            svgPath.setFill(color);
            svgPath.setStroke(color);
        } else {
            svgPath.setFill(Color.TRANSPARENT);
            svgPath.setStroke(color);
        }
    }

    public Color getColor() {
        return (Color) svgPath.getStroke();
    }

    public void setIcon(String name, Color color) {
        this.name = name != null ? name.toLowerCase() : "circle";
        updateSvg(color);
    }

    public String getName() {
        return name;
    }

    public double getSize() {
        return size;
    }

    public SVGPath getSvgPath() {
        return svgPath;
    }

    private void updateSvg(Color color) {
        String pathData = getSvgPathData(name);
        svgPath.setContent(pathData);

        double scale = size / 24.0;
        svgPath.setScaleX(scale);
        svgPath.setScaleY(scale);
        svgPath.setStrokeWidth(2.0);

        if (isFilledIcon(name)) {
            svgPath.setFill(color);
            svgPath.setStroke(color);
        } else {
            svgPath.setFill(Color.TRANSPARENT);
            svgPath.setStroke(color);
        }
    }

    private boolean isFilledIcon(String iconName) {
        return "square".equals(iconName) || "stop".equals(iconName) || "play".equals(iconName) || "pause".equals(iconName);
    }

    public static String getSvgPathData(String iconName) {
        if (iconName == null) return "";
        return switch (iconName.toLowerCase()) {
            case "power" -> "M12 2v10 M18.36 6.64a9 9 0 1 1-12.73 0";
            case "square", "stop" -> "M3 5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z";
            case "play" -> "M6 4l15 8-15 8z";
            case "pause" -> "M6 4h4v16H6z M14 4h4v16h-4z";
            case "box", "stage" -> "M21 8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16Z M3.27 6.96 12 12.01l8.73-5.05 M12 22.08V12";
            case "sliders" -> "M4 21v-7 M4 10V3 M12 21v-9 M12 8V3 M20 21v-5 M20 12V3 M1 14h6 M9 8h6 M17 16h6";
            case "grid", "layout-grid" -> "M3 3h7v7H3z M14 3h7v7h-7z M14 14h7v7h-7z M3 14h7v7H3z";
            case "layers" -> "m12.83 2.18a2 2 0 0 0-1.66 0L2.6 6.08a1 1 0 0 0 0 1.83l8.58 3.9a2 2 0 0 0 1.66 0l8.58-3.9a1 1 0 0 0 0-1.83Z M22 12.5l-8.58 3.9a2 2 0 0 1-1.66 0L2 12.5 M22 17.5l-8.58 3.9a2 2 0 0 1-1.66 0L2 17.5";
            case "cable", "network" -> "M4 12v6 M16 12v6 M8 12v2 M12 12v2 M3 18h18 M18 6h-4a2 2 0 0 0-2 2v4 M6 6h4a2 2 0 0 1 2 2v4";
            case "activity", "traffic" -> "M22 12h-4l-3 9L9 3l-3 9H2";
            case "x" -> "M18 6 6 18 M6 6l12 12";
            case "plus" -> "M5 12h14 M12 5v14";
            case "minus" -> "M5 12h14";
            case "lightbulb", "lamp" -> "M15 14c.2-1 .7-1.7 1.5-2.5 1-.9 1.5-2.2 1.5-3.5A6 6 0 0 0 6 8c0 1 .2 2.2 1.5 3.5.7.7 1.3 1.5 1.5 2.5 M9 18h6 M10 22h4";
            case "folder-open" -> "m6 14 1.5-2.9A2 2 0 0 1 9.24 10H20a2 2 0 0 1 1.94 2.5l-1.54 6a2 2 0 0 1-1.95 1.5H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h3.9a2 2 0 0 1 1.69.9l.81 1.2a2 2 0 0 0 1.67.9H18a2 2 0 0 1 2 2v2";
            case "save" -> "M15.2 3a2 2 0 0 1 1.4.6l3.8 3.8a2 2 0 0 1 .6 1.4V19a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z M17 21v-7a1 1 0 0 0-1-1H8a1 1 0 0 0-1 1v7 M7 3v4a1 1 0 0 0 1 1h7";
            case "settings" -> "M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z";
            case "search", "find" -> "M11 19a8 8 0 1 0 0-16 8 8 0 0 0 0 16z M21 21l-4.35-4.35";
            case "tag" -> "M12 2H2v10l9.29 9.29a2.41 2.41 0 0 0 3.42 0l6.58-6.58a2.41 2.41 0 0 0 0-3.42L12 2z M7 7h.01";
            case "sun" -> "M12 2v2 M12 20v2 M4.93 4.93l1.41 1.41 M17.66 17.66l1.41 1.41 M2 12h2 M20 12h2 M6.34 17.66l-1.41 1.41 M19.07 4.93l-1.41 1.41 M12 7a5 5 0 1 0 0 10 5 5 0 0 0 0-10z";
            default -> BOX;
        };
    }

    /**
     * Creates an SVGPath node rendered in Lucide vector outline style.
     * Kept for 100% backward compatibility with existing code.
     *
     * @param pathData  SVG path definition
     * @param size      width and height in pixels
     * @param hexColor  stroke color in hexadecimal format
     * @return ready-to-use SVGPath node
     */
    public static SVGPath create(String pathData, double size, String hexColor) {
        SVGPath path = new SVGPath();
        path.setContent(pathData);
        path.setStroke(Color.web(hexColor));
        path.setFill(Color.TRANSPARENT);
        path.setStrokeWidth(1.8);
        double scale = size / 24.0;
        path.setScaleX(scale);
        path.setScaleY(scale);
        return path;
    }
}
