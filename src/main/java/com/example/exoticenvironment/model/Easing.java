package com.example.exoticenvironment.model;

/** Fungsi easing keyframe animasi (nama mengikuti Blockbench/Bedrock). */
public final class Easing {
    private Easing() {}

    public static int id(String name) {
        if (name == null) return 0;
        return switch (name) {
            case "easeInSine" -> 1;
            case "easeOutSine" -> 2;
            case "easeInOutSine" -> 3;
            case "easeInQuad" -> 4;
            case "easeOutQuad" -> 5;
            case "easeInOutQuad" -> 6;
            case "easeInCubic" -> 7;
            case "easeOutCubic" -> 8;
            case "easeInOutCubic" -> 9;
            case "easeInElastic" -> 10;
            case "easeOutElastic" -> 11;
            case "easeInOutElastic" -> 12;
            case "easeInBack" -> 13;
            case "easeOutBack" -> 14;
            case "easeInOutBack" -> 15;
            case "step" -> 16;
            default -> 0; // linear
        };
    }

    private static final double C1 = 1.70158, C2 = C1 * 1.525, C3 = C1 + 1;
    private static final double C4 = (2 * Math.PI) / 3, C5 = (2 * Math.PI) / 4.5;

    public static float apply(int id, float tf) {
        double t = tf;
        double r = switch (id) {
            case 1 -> 1 - Math.cos(t * Math.PI / 2);
            case 2 -> Math.sin(t * Math.PI / 2);
            case 3 -> -(Math.cos(Math.PI * t) - 1) / 2;
            case 4 -> t * t;
            case 5 -> 1 - (1 - t) * (1 - t);
            case 6 -> t < 0.5 ? 2 * t * t : 1 - Math.pow(-2 * t + 2, 2) / 2;
            case 7 -> t * t * t;
            case 8 -> 1 - Math.pow(1 - t, 3);
            case 9 -> t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2;
            case 10 -> t <= 0 ? 0 : t >= 1 ? 1 : -Math.pow(2, 10 * t - 10) * Math.sin((t * 10 - 10.75) * C4);
            case 11 -> t <= 0 ? 0 : t >= 1 ? 1 : Math.pow(2, -10 * t) * Math.sin((t * 10 - 0.75) * C4) + 1;
            case 12 -> t <= 0 ? 0 : t >= 1 ? 1 : t < 0.5
                    ? -(Math.pow(2, 20 * t - 10) * Math.sin((20 * t - 11.125) * C5)) / 2
                    : Math.pow(2, -20 * t + 10) * Math.sin((20 * t - 11.125) * C5) / 2 + 1;
            case 13 -> C3 * t * t * t - C1 * t * t;
            case 14 -> 1 + C3 * Math.pow(t - 1, 3) + C1 * Math.pow(t - 1, 2);
            case 15 -> t < 0.5
                    ? (Math.pow(2 * t, 2) * ((C2 + 1) * 2 * t - C2)) / 2
                    : (Math.pow(2 * t - 2, 2) * ((C2 + 1) * (t * 2 - 2) + C2) + 2) / 2;
            case 16 -> t >= 1 ? 1 : 0;
            default -> t;
        };
        return (float) r;
    }
}
