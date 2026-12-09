package com.lucasli.meqr;

import android.graphics.Color;
import android.widget.TextView;

final class OrdinaryTagStyle {
    static boolean isWhite(MeQrProfile profile, String tag) {
        TagPair pair = profile.tagPair(tag);
        if (pair != null) return pair.isCB();
        TagReference reference = profile.referenceFor(tag);
        return reference != null && "white".equals(reference.appearance);
    }

    static int textColor(MeQrProfile profile, String tag, int[] colors) {
        TagReference reference = profile.referenceFor(tag);
        RemoteTagCatalog.Entry entry = reference == null ? RemoteTagCatalog.entryFor(tag)
                : RemoteTagCatalog.entryByID(reference.catalogID);
        String kind = entry == null ? reference == null ? null : reference.catalogKind : entry.kind;
        if ("work".equals(kind) || "group".equals(kind)) {
            for (int color : colors) if ((color & 0xFFFFFF) != 0xFFFFFF) return color;
        }
        int darkest = Color.WHITE;
        for (int color : colors) if (luminance(color) < luminance(darkest)) darkest = color;
        return darkened(darkest, 4.5);
    }

    static int[] outlineColors(int[] colors) {
        int[] result = colors.clone();
        for (int index = 0; index < result.length; index++) result[index] = darkened(result[index], 1.5);
        return result;
    }

    static void apply(TextView view, MeQrProfile profile, String tag, int[] colors) {
        if (isWhite(profile, tag)) {
            view.setTextColor(textColor(profile, tag, colors));
            view.setShadowLayer(0, 0, 0, Color.TRANSPARENT);
        } else new TagTextContrast(colors).apply(view);
    }

    private static double luminance(int color) {
        return .2126 * linear(Color.red(color)) + .7152 * linear(Color.green(color)) + .0722 * linear(Color.blue(color));
    }

    private static double linear(int value) {
        double channel = value / 255.0;
        return channel <= .04045 ? channel / 12.92 : Math.pow((channel + .055) / 1.055, 2.4);
    }

    static int darkened(int color, double contrast) {
        return darkened(color, contrast, false);
    }

    static int darkened(int color, double contrast, boolean preserveTint) {
        double originalContrast = 1.05 / (luminance(color) + .05);
        if (originalContrast >= contrast) return color;
        double red = Color.red(color), green = Color.green(color), blue = Color.blue(color);
        if (preserveTint) {
            double brightest = Math.max(red, Math.max(green, blue));
            double darkest = Math.min(red, Math.min(green, blue));
            if (brightest > darkest) {
                double boost = Math.min(1 + 2 * (1 - originalContrast / contrast), brightest / (brightest - darkest));
                red = Math.max(0, brightest - (brightest - red) * boost);
                green = Math.max(0, brightest - (brightest - green) * boost);
                blue = Math.max(0, brightest - (brightest - blue) * boost);
            }
        }
        double low = 0, high = 1;
        int result = Color.BLACK;
        for (int step = 0; step < 12; step++) {
            double scale = (low + high) / 2;
            int candidate = Color.rgb((int) (red * scale), (int) (green * scale), (int) (blue * scale));
            if (1.05 / (luminance(candidate) + .05) >= contrast) {
                result = candidate;
                low = scale;
            } else high = scale;
        }
        return result;
    }
}
