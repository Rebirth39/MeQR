package com.lucasli.meqr;

import android.graphics.Bitmap;
import android.graphics.Color;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import java.util.EnumMap;
import java.util.Map;

final class QrCodeGenerator {
    private QrCodeGenerator() {
    }

    static Bitmap generate(String content, int foregroundColor, int size) {
        return generateInternal(content, foregroundColor, size, Color.WHITE);
    }

    // 渲染路径专用：内容非法时返回 null，由调用方画占位，不把异常炸到 UI。
    static Bitmap tryGenerate(String content, int foregroundColor, int size) {
        try {
            return generate(content, foregroundColor, size);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    static Bitmap generateTransparent(String content, int foregroundColor, int size) {
        return generateInternal(content, foregroundColor, size, Color.TRANSPARENT);
    }

    static Bitmap generateColorLayered(String content, byte[] avatarJpeg, int size) {
        validateContent(content);
        Bitmap enhanced = MeQrColorLayer.generate(content, avatarJpeg, size);
        return enhanced != null ? enhanced : generate(content, Color.BLACK, size);
    }

    static int colorLayerPayloadCapacity(String content) {
        return MeQrColorLayer.payloadCapacity(content);
    }

    static String paddedForColorLayer(String content, int minimumPayloadCapacity) {
        return MeQrColorLayer.paddedContent(content, minimumPayloadCapacity);
    }

    private static Bitmap generateInternal(String content, int foregroundColor, int size, int backgroundColor) {
        validateContent(content);
        String value = content == null ? "" : content.trim();
        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.MARGIN, 1);
        hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        try {
            BitMatrix matrix = new QRCodeWriter().encode(value, BarcodeFormat.QR_CODE, size, size, hints);
            Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    bitmap.setPixel(x, y, matrix.get(x, y) ? foregroundColor : backgroundColor);
                }
            }
            return bitmap;
        } catch (WriterException exception) {
            throw new IllegalArgumentException("二维码内容过长，无法生成", exception);
        }
    }

    private static void validateContent(String content) {
        if (content == null || content.trim().isEmpty())
            throw new IllegalArgumentException("二维码内容不能为空");
        if (content.trim().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 7089)
            throw new IllegalArgumentException("二维码内容过长，无法生成");
    }
}
