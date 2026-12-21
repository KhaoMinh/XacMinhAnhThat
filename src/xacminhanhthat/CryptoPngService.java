/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package xacminhanhthat;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.MGF1ParameterSpec;
import java.security.spec.PSSParameterSpec;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.CRC32;
import javax.imageio.ImageIO;
/**
 *
 * @author Tranghv
 */
public class CryptoPngService {
    public static final String KEY_SIG = "RSA_PSS_SIG";
    public static final String KEY_HASH = "PIXEL_SHA256";
    public static final String KEY_CERT = "PKI_CERT_ID";

    private KeyPair rsaKeyPair;
    private final String certSubject = "CN=HUTECH-Forensics-CA, O=PKI-Demo, C=VN";

    public CryptoPngService() {
        try {
            generateRsa2048KeyPair();
        } catch (GeneralSecurityException e) {
            throw new RuntimeException("Lỗi khởi tạo cặp khóa RSA-2048: " + e.getMessage(), e);
        }
    }

    public final void generateRsa2048KeyPair() throws GeneralSecurityException {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
        kpg.initialize(2048);
        this.rsaKeyPair = kpg.generateKeyPair();
    }

    public String getCertSubject() {
        return certSubject;
    }

    public PublicKey getPublicKey() {
        return rsaKeyPair.getPublic();
    }

    public BufferedImage normalizeToArgb(BufferedImage src) {
        BufferedImage argb = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        argb.getGraphics().drawImage(src, 0, 0, null);
        return argb;
    }

    public String computePixelSha256(BufferedImage img) {
        try {
            BufferedImage argb = normalizeToArgb(img);
            int w = argb.getWidth();
            int h = argb.getHeight();
            int[] pixels = argb.getRGB(0, 0, w, h, null, 0, w);

            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(intToBytes(w));
            md.update(intToBytes(h));
            for (int px : pixels) {
                md.update(intToBytes(px));
            }
            return bytesToHex(md.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public String signSha256RsaPss(String hexHash) throws GeneralSecurityException {
        Signature sig = Signature.getInstance("RSASSA-PSS");
        PSSParameterSpec pssSpec = new PSSParameterSpec(
                "SHA-256",
                "MGF1",
                MGF1ParameterSpec.SHA256,
                32,
                1
        );
        sig.setParameter(pssSpec);
        sig.initSign(rsaKeyPair.getPrivate());
        sig.update(hexHash.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(sig.sign());
    }

    public boolean verifySha256RsaPss(String hexHash, String base64Sig) {
        if (hexHash == null || base64Sig == null || base64Sig.isBlank()) {
            return false;
        }
        try {
            Signature sig = Signature.getInstance("RSASSA-PSS");
            PSSParameterSpec pssSpec = new PSSParameterSpec(
                    "SHA-256",
                    "MGF1",
                    MGF1ParameterSpec.SHA256,
                    32,
                    1
            );
            sig.setParameter(pssSpec);
            sig.initVerify(rsaKeyPair.getPublic());
            sig.update(hexHash.getBytes(StandardCharsets.UTF_8));
            byte[] sigBytes = Base64.getDecoder().decode(base64Sig.trim());
            return sig.verify(sigBytes);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            return false;
        }
    }

    public void saveSignedPng(BufferedImage image, File outputFile, String pixelSha256, String base64Sig)
            throws IOException {
        ByteArrayOutputStream pngBaos = new ByteArrayOutputStream();
        BufferedImage argb = normalizeToArgb(image);
        if (!ImageIO.write(argb, "png", pngBaos)) {
            throw new IOException("Không thể ghi định dạng PNG.");
        }
        byte[] rawPng = pngBaos.toByteArray();

        Map<String, String> textChunks = new HashMap<>();
        textChunks.put(KEY_HASH, pixelSha256);
        textChunks.put(KEY_SIG, base64Sig);
        textChunks.put(KEY_CERT, certSubject);

        byte[] embeddedPng = injectPngTextChunks(rawPng, textChunks);
        try (FileOutputStream fos = new FileOutputStream(outputFile)) {
            fos.write(embeddedPng);
        }
    }

    public Map<String, String> readPngTextChunks(File pngFile) throws IOException {
        Map<String, String> result = new HashMap<>();
        byte[] data = readAllBytes(pngFile);
        if (data.length < 8) {
            return result;
        }
        int pos = 8;
        while (pos + 12 <= data.length) {
            int length = bytesToInt(data, pos);
            String type = new String(data, pos + 4, 4, StandardCharsets.US_ASCII);
            int dataStart = pos + 8;
            int dataEnd = dataStart + length;
            if (length < 0 || dataEnd + 4 > data.length) {
                break;
            }
            if ("tEXt".equals(type)) {
                int nullIdx = -1;
                for (int i = dataStart; i < dataEnd; i++) {
                    if (data[i] == 0) {
                        nullIdx = i;
                        break;
                    }
                }
                if (nullIdx > dataStart) {
                    String keyword = new String(data, dataStart, nullIdx - dataStart, StandardCharsets.ISO_8859_1);
                    String value = new String(data, nullIdx + 1, dataEnd - (nullIdx + 1), StandardCharsets.ISO_8859_1);
                    result.put(keyword, value);
                }
            }
            pos = dataEnd + 4;
        }
        return result;
    }

    private byte[] injectPngTextChunks(byte[] pngBytes, Map<String, String> entries) throws IOException {
        int iendPos = pngBytes.length - 12;
        ByteArrayOutputStream out = new ByteArrayOutputStream(pngBytes.length + 1024);
        out.write(pngBytes, 0, iendPos);

        for (Map.Entry<String, String> entry : entries.entrySet()) {
            byte[] keyBytes = entry.getKey().getBytes(StandardCharsets.ISO_8859_1);
            byte[] valBytes = entry.getValue().getBytes(StandardCharsets.ISO_8859_1);

            ByteArrayOutputStream chunkPayload = new ByteArrayOutputStream(keyBytes.length + 1 + valBytes.length);
            chunkPayload.write(keyBytes);
            chunkPayload.write(0);
            chunkPayload.write(valBytes);
            byte[] payload = chunkPayload.toByteArray();

            byte[] typeBytes = "tEXt".getBytes(StandardCharsets.US_ASCII);
            out.write(intToBytes(payload.length));
            out.write(typeBytes);
            out.write(payload);

            CRC32 crc = new CRC32();
            crc.update(typeBytes);
            crc.update(payload);
            out.write(intToBytes((int) crc.getValue()));
        }

        out.write(pngBytes, iendPos, pngBytes.length - iendPos);
        return out.toByteArray();
    }

    public static class VerificationReport {
        public final boolean pkiValid;
        public final boolean signatureValid;
        public final boolean pixelIntact;
        public final String embeddedHash;
        public final String currentHash;
        public final String statusCode;
        public final String detailMessage;

        public VerificationReport(boolean pkiValid, boolean signatureValid, boolean pixelIntact,
                                  String embeddedHash, String currentHash, String statusCode, String detailMessage) {
            this.pkiValid = pkiValid;
            this.signatureValid = signatureValid;
            this.pixelIntact = pixelIntact;
            this.embeddedHash = embeddedHash;
            this.currentHash = currentHash;
            this.statusCode = statusCode;
            this.detailMessage = detailMessage;
        }
    }

    public VerificationReport verifySignedPng(File pngFile, BufferedImage loadedImage) throws IOException {
        Map<String, String> chunks = readPngTextChunks(pngFile);
        String embeddedHash = chunks.get(KEY_HASH);
        String embeddedSig = chunks.get(KEY_SIG);
        String certId = chunks.get(KEY_CERT);

        boolean pkiValid = (certId != null && certId.contains("HUTECH-Forensics-CA")) && (getPublicKey() != null);
        boolean sigValid = pkiValid && verifySha256RsaPss(embeddedHash, embeddedSig);
        String currentHash = computePixelSha256(loadedImage);
        boolean pixelIntact = (embeddedHash != null) && embeddedHash.equalsIgnoreCase(currentHash);

        if (pkiValid && sigValid && pixelIntact) {
            return new VerificationReport(
                    true, true, true, embeddedHash, currentHash,
                    "VALID_IMAGE",
                    "ẢNH HỢP LỆ (NGUYÊN VẸN) — Chứng thư PKI hợp lệ, chữ ký RSA-PSS-2048-SHA256 hợp lệ và mã pixel_sha256 khớp hoàn toàn."
            );
        }

        String reason;
        if (embeddedHash == null || embeddedSig == null) {
            reason = "Không tìm thấy dữ liệu chữ ký RSA-PSS/pixel_sha256 nhúng hoặc ảnh đã bị lưu đè mất metadata.";
        } else if (!pixelIntact) {
            reason = "Mã pixel_sha256 thực tế khác mã pixel_sha256 khi ký (ảnh đã bị sửa pixel hoặc cắt/biến đổi).";
        } else {
            reason = "Chữ ký số RSA-PSS không khớp với dữ liệu đã ký.";
        }

        return new VerificationReport(
                pkiValid, sigValid, pixelIntact,
                embeddedHash != null ? embeddedHash : "(Không có)",
                currentHash,
                "TAMPERED_IMAGE",
                "PHÁT HIỆN ẢNH GIẢ MẠO (TAMPERED_IMAGE) — " + reason
        );
    }

    private static byte[] intToBytes(int v) {
        return new byte[]{
            (byte) ((v >>> 24) & 0xFF),
            (byte) ((v >>> 16) & 0xFF),
            (byte) ((v >>> 8) & 0xFF),
            (byte) (v & 0xFF)
        };
    }

    private static int bytesToInt(byte[] b, int offset) {
        return ((b[offset] & 0xFF) << 24)
                | ((b[offset + 1] & 0xFF) << 16)
                | ((b[offset + 2] & 0xFF) << 8)
                | (b[offset + 3] & 0xFF);
    }

    private static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    private static byte[] readAllBytes(File f) throws IOException {
        try (InputStream in = new FileInputStream(f); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) != -1) {
                out.write(buf, 0, r);
            }
            return out.toByteArray();
        }
    }
}
