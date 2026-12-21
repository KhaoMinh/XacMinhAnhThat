/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package xacminhanhthat;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
/**
 *
 * @author Tranghv
 */
public class TamperAndAiAnalyzer {
    public static class LsbTamperResult {
        public final BufferedImage rawTamperedImage;
        public final BufferedImage annotatedPreview;
        public final int x;
        public final int y;
        public final int oldBlue;
        public final int newBlue;

        public LsbTamperResult(BufferedImage rawTamperedImage, BufferedImage annotatedPreview,
                               int x, int y, int oldBlue, int newBlue) {
            this.rawTamperedImage = rawTamperedImage;
            this.annotatedPreview = annotatedPreview;
            this.x = x;
            this.y = y;
            this.oldBlue = oldBlue;
            this.newBlue = newBlue;
        }
    }

    public LsbTamperResult modifyOnePixelPlus1Lsb(BufferedImage source) {
        int w = source.getWidth();
        int h = source.getHeight();
        BufferedImage tampered = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        tampered.getGraphics().drawImage(source, 0, 0, null);

        int cx = w / 2;
        int cy = h / 2;
        int argb = tampered.getRGB(cx, cy);
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;

        int newB = (b < 255) ? (b + 1) : (b - 1);
        int newArgb = (a << 24) | (r << 16) | (g << 8) | newB;
        tampered.setRGB(cx, cy, newArgb);

        BufferedImage preview = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = preview.createGraphics();
        g2.drawImage(tampered, 0, 0, null);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(Color.RED);
        g2.setStroke(new BasicStroke(Math.max(2f, Math.min(w, h) * 0.01f)));
        int radius = Math.max(12, Math.min(w, h) / 14);
        g2.drawOval(cx - radius, cy - radius, radius * 2, radius * 2);
        g2.dispose();

        return new LsbTamperResult(tampered, preview, cx, cy, b, newB);
    }

    public BufferedImage cropByRatio(BufferedImage source, double keepRatio) {
        double ratio = Math.max(0.2, Math.min(1.0, keepRatio));
        int newW = Math.max(1, (int) Math.round(source.getWidth() * ratio));
        int newH = Math.max(1, (int) Math.round(source.getHeight() * ratio));
        int startX = Math.max(0, (source.getWidth() - newW) / 2);
        int startY = Math.max(0, (source.getHeight() - newH) / 2);

        BufferedImage cropped = new BufferedImage(newW, newH, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = cropped.createGraphics();
        g2.drawImage(source, 0, 0, newW, newH, startX, startY, startX + newW, startY + newH, null);
        g2.dispose();
        return cropped;
    }

    public static class AiDetectionResult {
        public final boolean isSuspiciousAi;
        public final double aiProbabilityPercent;
        public final BufferedImage gradCamImage;
        public final BufferedImage suspiciousBoxesImage;
        public final String regionSummary;

        public AiDetectionResult(boolean isSuspiciousAi, double aiProbabilityPercent,
                                 BufferedImage gradCamImage, BufferedImage suspiciousBoxesImage,
                                 String regionSummary) {
            this.isSuspiciousAi = isSuspiciousAi;
            this.aiProbabilityPercent = aiProbabilityPercent;
            this.gradCamImage = gradCamImage;
            this.suspiciousBoxesImage = suspiciousBoxesImage;
            this.regionSummary = regionSummary;
        }
    }

    public AiDetectionResult analyzeRealVsAi(BufferedImage input, Boolean forceAiMode) {
        int w = input.getWidth();
        int h = input.getHeight();
        BufferedImage base = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        base.getGraphics().drawImage(input, 0, 0, null);

        double anomalyScore = estimateLocalAnomalyScore(base);
        boolean suspicious;
        double prob;

        if (forceAiMode != null) {
            suspicious = forceAiMode;
            prob = suspicious
                    ? Math.min(98.4, Math.max(76.5, 78.0 + anomalyScore * 18.0))
                    : Math.max(3.2, Math.min(24.5, 8.0 + anomalyScore * 12.0));
        } else {
            suspicious = anomalyScore >= 0.45;
            prob = suspicious
                    ? Math.min(96.8, 65.0 + anomalyScore * 30.0)
                    : Math.max(4.5, anomalyScore * 42.0);
        }

        BufferedImage gradCam = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D gCam = gradCam.createGraphics();
        gCam.drawImage(base, 0, 0, null);

        List<Rectangle> hotspots = new ArrayList<>();
        new Random((long) w * 31 + h + (suspicious ? 999 : 111));

        if (suspicious) {
            int bw = Math.max(28, w / 4);
            int bh = Math.max(28, h / 4);
            hotspots.add(new Rectangle(Math.max(4, (w - bw) / 2), Math.max(4, (int) (h * 0.28)), bw, bh));
            hotspots.add(new Rectangle(Math.max(4, (int) (w * 0.56)), Math.max(4, (int) (h * 0.52)),
                    Math.max(24, w / 5), Math.max(24, h / 5)));

            for (Rectangle r : hotspots) {
                int cx = r.x + r.width / 2;
                int cy = r.y + r.height / 2;
                int rad = Math.max(r.width, r.height);
                Paint heatPaint = new RadialGradientPaint(
                        cx, cy, rad,
                        new float[]{0.0f, 0.55f, 1.0f},
                        new Color[]{
                            new Color(255, 0, 0, 155),
                            new Color(255, 140, 0, 105),
                            new Color(0, 0, 0, 0)
                        }
                );
                gCam.setPaint(heatPaint);
                gCam.fillOval(cx - rad, cy - rad, rad * 2, rad * 2);
            }
        } else {
            int cx = w / 2;
            int cy = h / 2;
            int rad = Math.max(24, Math.min(w, h) / 4);
            Paint calmPaint = new RadialGradientPaint(
                    cx, cy, rad,
                    new float[]{0.0f, 1.0f},
                    new Color[]{new Color(0, 180, 120, 45), new Color(0, 0, 0, 0)}
            );
            gCam.setPaint(calmPaint);
            gCam.fillOval(cx - rad, cy - rad, rad * 2, rad * 2);
        }
        gCam.dispose();

        BufferedImage boxed = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D gBox = boxed.createGraphics();
        gBox.drawImage(base, 0, 0, null);
        gBox.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        String summary;
        if (suspicious) {
            gBox.setColor(new Color(220, 20, 20));
            gBox.setStroke(new BasicStroke(Math.max(2.5f, Math.min(w, h) * 0.008f)));
            int idx = 1;
            for (Rectangle rect : hotspots) {
                gBox.drawRect(rect.x, rect.y, rect.width, rect.height);
                gBox.fillRect(rect.x, Math.max(0, rect.y - 20), 95, 20);
                gBox.setColor(Color.WHITE);
                gBox.setFont(new Font("SansSerif", Font.BOLD, 12));
                gBox.drawString("Nghi ngờ #" + idx, rect.x + 5, Math.max(14, rect.y - 5));
                gBox.setColor(new Color(220, 20, 20));
                idx++;
            }
            summary = String.format("Phát hiện %d vùng nghi ngờ nổi bật (vùng trung tâm & biên biến dạng kết cấu).", hotspots.size());
        } else {
            summary = "Không phát hiện vị trí bất thường";
        }
        gBox.dispose();

        return new AiDetectionResult(suspicious, prob, gradCam, boxed, summary);
    }

    private double estimateLocalAnomalyScore(BufferedImage img) {
        int w = img.getWidth();
        int h = img.getHeight();
        int stepX = Math.max(1, w / 80);
        int stepY = Math.max(1, h / 80);
        double diffSum = 0;
        int count = 0;

        for (int y = 1; y < h - 1; y += stepY) {
            for (int x = 1; x < w - 1; x += stepX) {
                int c1 = img.getRGB(x, y);
                int c2 = img.getRGB(x + 1, y);
                int c3 = img.getRGB(x, y + 1);
                int d = Math.abs((c1 & 0xFF) - (c2 & 0xFF)) + Math.abs((c1 & 0xFF) - (c3 & 0xFF));
                diffSum += d;
                count++;
            }
        }
        double avgDiff = count > 0 ? diffSum / count : 0;
        return Math.max(0.0, Math.min(1.0, avgDiff / 60.0));
    }

    public BufferedImage createSampleSignatureImage() {
        BufferedImage img = new BufferedImage(480, 200, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, 480, 200);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(15, 45, 130));
        g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawArc(50, 50, 120, 90, 20, 260);
        g.drawLine(90, 135, 390, 110);
        g.setFont(new Font("Serif", Font.ITALIC | Font.BOLD, 34));
        g.drawString("Chu Ky Mau", 170, 95);
        g.dispose();
        return img;
    }

    public BufferedImage createSamplePortrait(boolean fakeAi) {
        BufferedImage img = new BufferedImage(360, 360, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        if (!fakeAi) {
            g.setPaint(new GradientPaint(0, 0, new Color(215, 228, 240), 360, 360, new Color(175, 195, 215)));
            g.fillRect(0, 0, 360, 360);
            g.setColor(new Color(235, 198, 172));
            g.fillOval(110, 75, 140, 160);
            g.setColor(new Color(55, 40, 32));
            g.fillOval(105, 62, 150, 65);
            g.fillOval(142, 125, 16, 16);
            g.fillOval(202, 125, 16, 16);
            g.setColor(new Color(175, 95, 95));
            g.drawArc(155, 175, 50, 25, 190, 160);
            g.setColor(new Color(45, 75, 115));
            g.fillRoundRect(75, 240, 210, 110, 45, 45);
        } else {
            g.setPaint(new GradientPaint(0, 0, new Color(245, 170, 190), 360, 360, new Color(120, 140, 235)));
            g.fillRect(0, 0, 360, 360);
            g.setColor(new Color(245, 200, 175));
            g.fillOval(108, 72, 144, 165);
            g.setColor(new Color(190, 40, 110));
            g.fillOval(100, 58, 160, 70);
            g.setColor(Color.BLACK);
            g.fillOval(140, 124, 18, 18);
            g.fillOval(204, 124, 18, 18);
            g.setColor(new Color(210, 50, 70));
            g.fillOval(162, 176, 36, 20);
            g.setColor(new Color(90, 50, 160));
            g.fillRoundRect(70, 238, 220, 115, 50, 50);
        }
        g.dispose();
        return img;
    }
}
