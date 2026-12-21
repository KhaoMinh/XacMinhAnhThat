package xacminhanhthat;

import java.awt.Desktop;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;

public class TaoMinhChungChuaBaoVe {

    public static void main(String[] args) throws Exception {
        CryptoPngService crypto = new CryptoPngService();
        TamperAndAiAnalyzer analyzer = new TamperAndAiAnalyzer();

        // Lưu ra thư mục riêng trong user folder để không làm bẩn project/repo Git
        File outDir = new File(System.getProperty("user.home"), "MinhChung_ChuaBaoVe");
        outDir.mkdirs();

        // 1. Tạo ảnh chữ ký mẫu 480x200 dạng PNG thường (chưa ký số)
        BufferedImage plainImg = analyzer.createSampleSignatureImage();
        File plainFile = new File(outDir, "chuky_chuaky.png");
        ImageIO.write(plainImg, "png", plainFile);

        // 2. Sửa 1 điểm ảnh (+1 LSB) bằng đúng hàm của nhóm, lấy rawTamperedImage (không vòng tròn đỏ)
        TamperAndAiAnalyzer.LsbTamperResult lsbRes = analyzer.modifyOnePixelPlus1Lsb(plainImg);
        File lsbFile = new File(outDir, "chuky_chuaky_1px.png");
        ImageIO.write(lsbRes.rawTamperedImage, "png", lsbFile);

        // 3. Lưu rồi đọc lại ảnh đã sửa (mô phỏng mở lại tệp PNG thường)
        BufferedImage reloadedImg = ImageIO.read(lsbFile);
        File reloadFile = new File(outDir, "chuky_chuaky_1px_luulai.png");
        ImageIO.write(reloadedImg, "png", reloadFile);

        // 4. Cắt ảnh còn 80% (480x200 -> 384x160) bằng đúng hàm cropByRatio của nhóm
        BufferedImage cropImg = analyzer.cropByRatio(plainImg, 0.8);
        File cropFile = new File(outDir, "chuky_chuaky_crop80.png");
        ImageIO.write(cropImg, "png", cropFile);

        // In 3 khung đối chiếu sẵn cho Hình 4.8, 4.9, 4.10
        System.out.println("=========================================================================");
        System.out.println("[HINH 4.8] CHUA BAO VE - SUA 1 DIEM ANH (+1 LSB tai ("
                + lsbRes.x + "," + lsbRes.y + "): Blue " + lsbRes.oldBlue + " -> " + lsbRes.newBlue + ")");
        printInfo(crypto, plainFile, lsbRes.x, lsbRes.y);
        printInfo(crypto, lsbFile, lsbRes.x, lsbRes.y);

        System.out.println("=========================================================================");
        System.out.println("[HINH 4.9] CHUA BAO VE - LUU ROI MO LAI ANH DA SUA");
        printInfo(crypto, reloadFile, lsbRes.x, lsbRes.y);

        System.out.println("=========================================================================");
        System.out.println("[HINH 4.10] CHUA BAO VE - CAT ANH CON 80% (CROP)");
        printInfo(crypto, plainFile, -1, -1);
        printInfo(crypto, cropFile, -1, -1);
        System.out.println("=========================================================================");
        System.out.println("Thu muc anh: " + outDir.getAbsolutePath());

        // Tự động mở thư mục chứa ảnh trong File Explorer
        if (Desktop.isDesktopSupported()) {
            Desktop.getDesktop().open(outDir);
        }
    }

    private static void printInfo(CryptoPngService crypto, File file, int px, int py) throws IOException {
        BufferedImage img = ImageIO.read(file);
        Map<String, String> textChunks = crypto.readPngTextChunks(file);
        String pixelInfo = (px >= 0 && py >= 0)
                ? " | Blue(" + px + "," + py + ")=" + (img.getRGB(px, py) & 0xFF)
                : "";

        System.out.println("File        : " + file.getName()
                + " (" + img.getWidth() + "x" + img.getHeight() + pixelInfo + ")");
        System.out.println("PNG Chunks  : " + readChunkNames(file));
        System.out.println("Chu ky tEXt : " + (textChunks.isEmpty() ? "(Khong co)" : textChunks.keySet()));
        System.out.println("PIXEL_SHA256: " + crypto.computePixelSha256(img));
        System.out.println();
    }

    private static String readChunkNames(File file) throws IOException {
        byte[] data = Files.readAllBytes(file.toPath());
        List<String> names = new ArrayList<>();
        int pos = 8;
        while (pos + 12 <= data.length) {
            int len = ((data[pos] & 0xFF) << 24)
                    | ((data[pos + 1] & 0xFF) << 16)
                    | ((data[pos + 2] & 0xFF) << 8)
                    | (data[pos + 3] & 0xFF);
            if (len < 0 || pos + 12 + len > data.length) {
                break;
            }
            names.add(new String(data, pos + 4, 4, StandardCharsets.US_ASCII));
            pos += 12 + len;
        }
        return String.join(", ", names);
    }
}