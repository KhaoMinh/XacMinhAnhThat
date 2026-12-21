/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/GUIForms/JFrame.java to edit this template
 */

package xacminhanhthat;
import xacminhanhthat.CryptoPngService.VerificationReport;
import xacminhanhthat.TamperAndAiAnalyzer.AiDetectionResult;
import xacminhanhthat.TamperAndAiAnalyzer.LsbTamperResult;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.TitledBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
/**
 *
 * @author Tranghv
 */
public class XacMinhAnh extends javax.swing.JFrame {
    private static final java.util.logging.Logger logger = java.util.logging.Logger.getLogger(XacMinhAnh.class.getName());
    private final CryptoPngService cryptoService = new CryptoPngService();
    private final TamperAndAiAnalyzer analyzer = new TamperAndAiAnalyzer();

    // Biến trạng thái Tab 1, 2, 3
    private BufferedImage tab1InputImage;
    private BufferedImage tab1SignedImage;
    private String tab1PixelSha256;
    private String tab1SignatureBase64;
    private File lastExportedSignedPngFile;

    private File tab2CurrentFile;
    private BufferedImage tab2CurrentImage;
    private BufferedImage tab2RawTamperedImage;

    private BufferedImage tab3InputImage;
    private Boolean tab3ForcedLabel = null;

    // Thành phần giao diện
    private JLabel lblTab1Preview;
    private JTextArea txtTab1Log;
    private JButton btnTab1DownloadPng;

    private JLabel lblTab2Preview;
    private JLabel lblTab2StatusBanner;
    private JTextField txtTab2EmbeddedHash;
    private JTextField txtTab2CurrentHash;
    private JTextArea txtTab2Log;
    private JSpinner spnCropRatio;
    private JButton btnTab2SaveTampered1px;

    private JLabel lblTab3Banner;
    private JLabel lblTab3Original;
    private JLabel lblTab3GradCam;
    private JLabel lblTab3SuspectBox;
    private JLabel lblTab3RegionNote;
    /** Creates new form XacMinhAnh */
    public XacMinhAnh() {
        initComponents();
        setTitle("Thực nghiệm PKI Chữ ký số PNG & Phát hiện giả mạo / AI");
        setSize(1220, 820);
        setLocationRelativeTo(null);

        JTabbedPane tabbedPane = new JTabbedPane();
        tabbedPane.setFont(new Font("SansSerif", Font.BOLD, 13));
        tabbedPane.addTab("1. Ký số ảnh / chữ ký", buildTab1Sign());
        tabbedPane.addTab("2. Kiểm tra & Thử giả mạo", buildTab2VerifyAndTamper());
        tabbedPane.addTab("3. Ảnh thật & Ảnh nghi ngờ AI", buildTab3RealVsAi());

        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(tabbedPane, BorderLayout.CENTER);

        loadDefaultSamples();
    }

    private void loadDefaultSamples() {
        tab1InputImage = analyzer.createSampleSignatureImage();
        showImageInLabel(lblTab1Preview, tab1InputImage, 420, 220);

        tab3InputImage = analyzer.createSamplePortrait(false);
        tab3ForcedLabel = false;
        runAiAnalysis();
    }

    // ==================== TAB 1 ====================
    private JPanel buildTab1Sign() {
        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JPanel topBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        JButton btnUpload = new JButton("Tải ảnh chữ ký lên...");
        JButton btnSample = new JButton("Dùng chữ ký mẫu");
        JButton btnSignExport = new JButton("Ký số & xuất file ảnh");
        btnTab1DownloadPng = new JButton("Tải file ảnh đã ký (.png)");
        btnTab1DownloadPng.setEnabled(false);

        btnSignExport.setBackground(new Color(25, 118, 210));
        btnSignExport.setForeground(Color.WHITE);
        btnSignExport.setOpaque(true);

        topBar.add(btnUpload);
        topBar.add(btnSample);
        topBar.add(btnSignExport);
        topBar.add(btnTab1DownloadPng);
        root.add(topBar, BorderLayout.NORTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        split.setResizeWeight(0.45);

        lblTab1Preview = new JLabel("Chưa có ảnh", SwingConstants.CENTER);
        lblTab1Preview.setBorder(new TitledBorder("Xem trước ảnh chữ ký (PNG không nén)"));
        split.setLeftComponent(lblTab1Preview);

        txtTab1Log = new JTextArea();
        txtTab1Log.setEditable(false);
        txtTab1Log.setFont(new Font("Monospaced", Font.PLAIN, 12));
        JScrollPane scroll = new JScrollPane(txtTab1Log);
        scroll.setBorder(new TitledBorder("Thông tin pixel_sha256 & Chữ ký RSA-PSS-2048-SHA256"));
        split.setRightComponent(scroll);

        root.add(split, BorderLayout.CENTER);

        btnUpload.addActionListener(e -> {
            BufferedImage img = chooseImageFile();
            if (img != null) {
                tab1InputImage = cryptoService.normalizeToArgb(img);
                tab1SignedImage = null;
                btnTab1DownloadPng.setEnabled(false);
                showImageInLabel(lblTab1Preview, tab1InputImage, 420, 220);
                txtTab1Log.setText("Đã tải ảnh (" + tab1InputImage.getWidth() + "x" + tab1InputImage.getHeight()
                        + "). Bấm [Ký số & xuất file ảnh] để ký.\n");
            }
        });

        btnSample.addActionListener(e -> {
            tab1InputImage = analyzer.createSampleSignatureImage();
            tab1SignedImage = null;
            btnTab1DownloadPng.setEnabled(false);
            showImageInLabel(lblTab1Preview, tab1InputImage, 420, 220);
            txtTab1Log.setText("Đã nạp ảnh chữ ký mẫu.\n");
        });

        btnSignExport.addActionListener(e -> performSignAndPrepareExport());
        btnTab1DownloadPng.addActionListener(e -> performDownloadSignedPng());

        return root;
    }

    private void performSignAndPrepareExport() {
        if (tab1InputImage == null) {
            JOptionPane.showMessageDialog(this, "Vui lòng tải ảnh chữ ký trước.");
            return;
        }
        try {
            tab1SignedImage = cryptoService.normalizeToArgb(tab1InputImage);
            tab1PixelSha256 = cryptoService.computePixelSha256(tab1SignedImage);
            tab1SignatureBase64 = cryptoService.signSha256RsaPss(tab1PixelSha256);
            btnTab1DownloadPng.setEnabled(true);

            showImageInLabel(lblTab1Preview, tab1SignedImage, 420, 220);
            txtTab1Log.setText(
                    "=== KÝ SỐ THÀNH CÔNG (RSA-PSS-2048-SHA256) ===\n"
                    + "Chứng thư PKI : " + cryptoService.getCertSubject() + "\n"
                    + "Định dạng     : PNG không nén (ARGB, " + tab1SignedImage.getWidth() + "x" + tab1SignedImage.getHeight() + ")\n"
                    + "pixel_sha256  : " + tab1PixelSha256 + "\n"
                    + "Chữ ký (Base64): " + tab1SignatureBase64 + "\n\n"
                    + "Hãy bấm [Tải file ảnh đã ký (.png)] để lưu file có nhúng chữ ký & hash."
            );
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Lỗi ký số: " + ex.getMessage(), "Lỗi", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void performDownloadSignedPng() {
        if (tab1SignedImage == null || tab1PixelSha256 == null || tab1SignatureBase64 == null) {
            return;
        }
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("chu_ky_da_ky.png"));
        chooser.setFileFilter(new FileNameExtensionFilter("PNG Image (*.png)", "png"));
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            File target = ensureExtension(chooser.getSelectedFile(), "png");
            try {
                cryptoService.saveSignedPng(tab1SignedImage, target, tab1PixelSha256, tab1SignatureBase64);
                lastExportedSignedPngFile = target;
                txtTab1Log.append("\n[ĐÃ LƯU FILE PNG]: " + target.getAbsolutePath());
                JOptionPane.showMessageDialog(this, "Đã xuất file PNG đã ký:\n" + target.getAbsolutePath());
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(this, "Lỗi lưu file PNG: " + ex.getMessage(), "Lỗi", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    // ==================== TAB 2 ====================
    private JPanel buildTab2VerifyAndTamper() {
        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JPanel topControls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 5));
        JButton btnLoadPng = new JButton("Tải file .png đã ký...");
        JButton btnUseLastSigned = new JButton("Lấy file vừa ký ở Tab 1");
        JButton btnVerifyNow = new JButton("Xác minh tính toàn vẹn");
        JButton btnLsbPlus1 = new JButton("Sửa 1 điểm ảnh (+1 LSB)");
        btnTab2SaveTampered1px = new JButton("Lưu _tampered_1px.png");
        btnTab2SaveTampered1px.setEnabled(false);

        JLabel lblCrop = new JLabel("Tỷ lệ giữ lại (Crop):");
        spnCropRatio = new JSpinner(new SpinnerNumberModel(80, 20, 100, 5));
        JButton btnCrop = new JButton("Cắt ảnh (Crop)");

        topControls.add(btnLoadPng);
        topControls.add(btnUseLastSigned);
        topControls.add(btnVerifyNow);
        topControls.add(btnLsbPlus1);
        topControls.add(btnTab2SaveTampered1px);
        topControls.add(lblCrop);
        topControls.add(spnCropRatio);
        topControls.add(btnCrop);

        JPanel northContainer = new JPanel(new BorderLayout(5, 5));
        northContainer.add(topControls, BorderLayout.NORTH);

        lblTab2StatusBanner = new JLabel("CHƯA KIỂM TRA ẢNH", SwingConstants.CENTER);
        lblTab2StatusBanner.setFont(new Font("SansSerif", Font.BOLD, 15));
        lblTab2StatusBanner.setOpaque(true);
        lblTab2StatusBanner.setBackground(new Color(230, 232, 236));
        lblTab2StatusBanner.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        northContainer.add(lblTab2StatusBanner, BorderLayout.SOUTH);

        root.add(northContainer, BorderLayout.NORTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        split.setResizeWeight(0.45);

        lblTab2Preview = new JLabel("Chưa có ảnh kiểm tra", SwingConstants.CENTER);
        lblTab2Preview.setBorder(new TitledBorder("Ảnh kiểm tra / Vị trí giả mạo"));
        split.setLeftComponent(lblTab2Preview);

        JPanel rightPanel = new JPanel(new BorderLayout(6, 6));
        JPanel hashPanel = new JPanel(new GridLayout(2, 2, 6, 6));
        hashPanel.setBorder(new TitledBorder("Đối chiếu mã băm pixel_sha256"));
        txtTab2EmbeddedHash = new JTextField();
        txtTab2EmbeddedHash.setEditable(false);
        txtTab2CurrentHash = new JTextField();
        txtTab2CurrentHash.setEditable(false);
        hashPanel.add(new JLabel("Hash nhúng khi ký:"));
        hashPanel.add(txtTab2EmbeddedHash);
        hashPanel.add(new JLabel("Hash thực tế hiện tại:"));
        hashPanel.add(txtTab2CurrentHash);
        rightPanel.add(hashPanel, BorderLayout.NORTH);

        txtTab2Log = new JTextArea();
        txtTab2Log.setEditable(false);
        txtTab2Log.setFont(new Font("Monospaced", Font.PLAIN, 12));
        JScrollPane scroll = new JScrollPane(txtTab2Log);
        scroll.setBorder(new TitledBorder("Kết quả kiểm tra PKI, Chữ ký & Giả mạo"));
        rightPanel.add(scroll, BorderLayout.CENTER);

        split.setRightComponent(rightPanel);
        root.add(split, BorderLayout.CENTER);

        btnLoadPng.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setFileFilter(new FileNameExtensionFilter("PNG Image (*.png)", "png"));
            if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                loadTab2File(chooser.getSelectedFile());
            }
        });

        btnUseLastSigned.addActionListener(e -> {
            if (lastExportedSignedPngFile != null && lastExportedSignedPngFile.exists()) {
                loadTab2File(lastExportedSignedPngFile);
            } else {
                JOptionPane.showMessageDialog(this, "Chưa có file .png đã ký được tải xuống ở Tab 1.");
            }
        });

        btnVerifyNow.addActionListener(e -> runTab2Verification());
        btnLsbPlus1.addActionListener(e -> runTab2LsbTamper());
        btnTab2SaveTampered1px.addActionListener(e -> saveTab2Tampered1px());
        btnCrop.addActionListener(e -> runTab2CropTamper());

        return root;
    }

    private void loadTab2File(File f) {
        try {
            BufferedImage img = ImageIO.read(f);
            if (img == null) {
                JOptionPane.showMessageDialog(this, "Không thể đọc ảnh từ file: " + f.getName());
                return;
            }
            tab2CurrentFile = f;
            tab2CurrentImage = cryptoService.normalizeToArgb(img);
            tab2RawTamperedImage = null;
            btnTab2SaveTampered1px.setEnabled(false);
            showImageInLabel(lblTab2Preview, tab2CurrentImage, 420, 260);
            runTab2Verification();
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Lỗi mở file: " + ex.getMessage());
        }
    }

    private void runTab2Verification() {
        if (tab2CurrentImage == null) {
            JOptionPane.showMessageDialog(this, "Vui lòng tải file .png để kiểm tra.");
            return;
        }
        try {
            VerificationReport rep;
            if (tab2CurrentFile != null && tab2CurrentFile.exists()) {
                rep = cryptoService.verifySignedPng(tab2CurrentFile, tab2CurrentImage);
            } else {
                String curHash = cryptoService.computePixelSha256(tab2CurrentImage);
                rep = new VerificationReport(
                        true, false, false, "(Ảnh bộ nhớ tạm chưa lưu file)", curHash,
                        "TAMPERED_IMAGE",
                        "PHÁT HIỆN ẢNH GIẢ MẠO (TAMPERED_IMAGE) — Dữ liệu pixel đã thay đổi so với bản ký gốc."
                );
            }

            txtTab2EmbeddedHash.setText(rep.embeddedHash);
            txtTab2CurrentHash.setText(rep.currentHash);

            if ("VALID_IMAGE".equals(rep.statusCode)) {
                lblTab2StatusBanner.setBackground(new Color(46, 125, 50));
                lblTab2StatusBanner.setForeground(Color.WHITE);
                lblTab2StatusBanner.setText("ẢNH HỢP LỆ (NGUYÊN VẸN)");
            } else {
                lblTab2StatusBanner.setBackground(new Color(198, 40, 40));
                lblTab2StatusBanner.setForeground(Color.WHITE);
                lblTab2StatusBanner.setText("PHÁT HIỆN ẢNH GIẢ MẠO (" + rep.statusCode + ")");
            }

            txtTab2Log.setText(
                    "Chứng thư PKI : " + (rep.pkiValid ? "Hợp lệ" : "Không hợp lệ") + "\n"
                    + "Chữ ký số     : " + (rep.signatureValid ? "Hợp lệ" : "Không hợp lệ") + "\n"
                    + "Toàn vẹn pixel: " + (rep.pixelIntact ? "Khớp" : "Không khớp") + "\n"
                    + "Trạng thái    : " + rep.statusCode + "\n"
                    + "Chi tiết      : " + rep.detailMessage + "\n"
            );
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Lỗi xác minh: " + ex.getMessage());
        }
    }

    private void runTab2LsbTamper() {
        if (tab2CurrentImage == null) {
            JOptionPane.showMessageDialog(this, "Vui lòng tải file .png ở Bước 2a trước.");
            return;
        }
        LsbTamperResult res = analyzer.modifyOnePixelPlus1Lsb(tab2CurrentImage);
        tab2CurrentImage = res.rawTamperedImage;
        tab2RawTamperedImage = res.rawTamperedImage;
        tab2CurrentFile = null;
        btnTab2SaveTampered1px.setEnabled(true);

        showImageInLabel(lblTab2Preview, res.annotatedPreview, 420, 260);
        runTab2Verification();
        txtTab2Log.append(String.format(
                "\n[KỊCH BẢN +1 LSB]: Đã sửa 1 pixel tại tâm (%d, %d), kênh Blue tăng từ %d -> %d (khoanh đỏ vị trí sửa).",
                res.x, res.y, res.oldBlue, res.newBlue
        ));
    }

    private void saveTab2Tampered1px() {
        if (tab2RawTamperedImage == null) {
            return;
        }
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("chu_ky_tampered_1px.png"));
        chooser.setFileFilter(new FileNameExtensionFilter("PNG Image (*.png)", "png"));
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            File out = ensureExtension(chooser.getSelectedFile(), "png");
            try {
                ImageIO.write(tab2RawTamperedImage, "png", out);
                tab2CurrentFile = out;
                JOptionPane.showMessageDialog(this, "Đã lưu file giả mạo:\n" + out.getAbsolutePath()
                        + "\nBạn có thể tải file này lên lại để xác nhận vẫn báo TAMPERED_IMAGE.");
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(this, "Lỗi lưu file: " + ex.getMessage());
            }
        }
    }

    private void runTab2CropTamper() {
        if (tab2CurrentImage == null) {
            JOptionPane.showMessageDialog(this, "Vui lòng tải file .png ở Bước 2a trước.");
            return;
        }
        int percent = (Integer) spnCropRatio.getValue();
        double ratio = percent / 100.0;
        int oldW = tab2CurrentImage.getWidth();
        int oldH = tab2CurrentImage.getHeight();

        BufferedImage cropped = analyzer.cropByRatio(tab2CurrentImage, ratio);
        tab2CurrentImage = cropped;
        tab2CurrentFile = null;
        btnTab2SaveTampered1px.setEnabled(false);

        showImageInLabel(lblTab2Preview, cropped, 420, 260);
        runTab2Verification();
        txtTab2Log.append(String.format(
                "\n[KỊCH BẢN CROP %d%%]: Kích thước đổi từ %dx%d -> %dx%d. Mã băm thực tế khác mã băm khi ký.",
                percent, oldW, oldH, cropped.getWidth(), cropped.getHeight()
        ));
    }

    // ==================== TAB 3 ====================
    private JPanel buildTab3RealVsAi() {
        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JPanel north = new JPanel(new BorderLayout(6, 6));
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));

        JButton btnSampleReal = new JButton("Mẫu Ảnh thật (Real)");
        JButton btnSampleFake = new JButton("Mẫu Ảnh nghi ngờ AI (Fake)");
        JButton btnUploadAiTest = new JButton("Tải ảnh lên kiểm tra...");

        controls.add(btnSampleReal);
        controls.add(btnSampleFake);
        controls.add(btnUploadAiTest);
        north.add(controls, BorderLayout.NORTH);

        lblTab3Banner = new JLabel("", SwingConstants.CENTER);
        lblTab3Banner.setFont(new Font("SansSerif", Font.BOLD, 14));
        lblTab3Banner.setOpaque(true);
        lblTab3Banner.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        north.add(lblTab3Banner, BorderLayout.SOUTH);

        root.add(north, BorderLayout.NORTH);

        JPanel grid3 = new JPanel(new GridLayout(1, 3, 10, 10));
        lblTab3Original = new JLabel("", SwingConstants.CENTER);
        lblTab3Original.setBorder(new TitledBorder("1. Ảnh đầu vào"));

        lblTab3GradCam = new JLabel("", SwingConstants.CENTER);
        lblTab3GradCam.setBorder(new TitledBorder("2. Bản đồ nhiệt Grad-CAM"));

        lblTab3SuspectBox = new JLabel("", SwingConstants.CENTER);
        lblTab3SuspectBox.setBorder(new TitledBorder("3. Vùng vị trí nghi ngờ"));

        grid3.add(lblTab3Original);
        grid3.add(lblTab3GradCam);
        grid3.add(lblTab3SuspectBox);
        root.add(grid3, BorderLayout.CENTER);

        JPanel south = new JPanel(new GridLayout(2, 1, 4, 4));
        lblTab3RegionNote = new JLabel("Vị trí: Không phát hiện vị trí bất thường");
        lblTab3RegionNote.setFont(new Font("SansSerif", Font.BOLD, 12));

        JLabel lblBenchmark = new JLabel(
                "Tham chiếu kiểm chứng mô hình: CIFAKE đạt độ chính xác 90.00%, ROC-AUC = 0.9733 | "
                + "FaceForensics++ đạt 73.70%, ROC-AUC = 0.8053."
        );
        south.add(lblTab3RegionNote);
        south.add(lblBenchmark);
        root.add(south, BorderLayout.SOUTH);

        btnSampleReal.addActionListener(e -> {
            tab3InputImage = analyzer.createSamplePortrait(false);
            tab3ForcedLabel = false;
            runAiAnalysis();
        });

        btnSampleFake.addActionListener(e -> {
            tab3InputImage = analyzer.createSamplePortrait(true);
            tab3ForcedLabel = true;
            runAiAnalysis();
        });

        btnUploadAiTest.addActionListener(e -> {
            BufferedImage img = chooseImageFile();
            if (img != null) {
                tab3InputImage = cryptoService.normalizeToArgb(img);
                tab3ForcedLabel = null;
                runAiAnalysis();
            }
        });

        return root;
    }

    private void runAiAnalysis() {
        if (tab3InputImage == null) {
            return;
        }
        AiDetectionResult res = analyzer.analyzeRealVsAi(tab3InputImage, tab3ForcedLabel);

        if (!res.isSuspiciousAi) {
            lblTab3Banner.setBackground(new Color(46, 125, 50));
            lblTab3Banner.setForeground(Color.WHITE);
            lblTab3Banner.setText(String.format(
                    "KẾT QUẢ: ẢNH THẬT (Xác suất nghi ngờ AI: %.1f%% — dưới ngưỡng cảnh báo)",
                    res.aiProbabilityPercent
            ));
        } else {
            lblTab3Banner.setBackground(new Color(198, 40, 40));
            lblTab3Banner.setForeground(Color.WHITE);
            lblTab3Banner.setText(String.format(
                    "CẢNH BÁO: NGHI NGỜ ẢNH AI / GIẢ MẠO (Xác suất nghi ngờ AI: %.1f%%)",
                    res.aiProbabilityPercent
            ));
        }

        showImageInLabel(lblTab3Original, tab3InputImage, 330, 330);
        showImageInLabel(lblTab3GradCam, res.gradCamImage, 330, 330);
        showImageInLabel(lblTab3SuspectBox, res.suspiciousBoxesImage, 330, 330);
        lblTab3RegionNote.setText("Vị trí nghi ngờ: " + res.regionSummary);
    }

    // ==================== TIỆN ÍCH ====================
    private BufferedImage chooseImageFile() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("Image files (JPG, PNG, BMP)", "jpg", "jpeg", "png", "bmp"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                BufferedImage img = ImageIO.read(chooser.getSelectedFile());
                if (img == null) {
                    JOptionPane.showMessageDialog(this, "File không phải ảnh hợp lệ.");
                }
                return img;
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(this, "Lỗi đọc ảnh: " + ex.getMessage());
            }
        }
        return null;
    }

    private void showImageInLabel(JLabel label, BufferedImage img, int maxW, int maxH) {
        if (img == null) {
            label.setIcon(null);
            label.setText("Không có ảnh");
            return;
        }
        double scale = Math.min((double) maxW / img.getWidth(), (double) maxH / img.getHeight());
        scale = Math.min(scale, 1.5);
        int w = Math.max(1, (int) Math.round(img.getWidth() * scale));
        int h = Math.max(1, (int) Math.round(img.getHeight() * scale));
        Image scaled = img.getScaledInstance(w, h, Image.SCALE_SMOOTH);
        label.setText(null);
        label.setIcon(new ImageIcon(scaled));
    }

    private File ensureExtension(File f, String ext) {
        String name = f.getName().toLowerCase();
        if (!name.endsWith("." + ext.toLowerCase())) {
            return new File(f.getParentFile(), f.getName() + "." + ext);
        }
        return f;
    }

    /** This method is called from within the constructor to
     * initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is
     * always regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        setDefaultCloseOperation(javax.swing.WindowConstants.EXIT_ON_CLOSE);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 400, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 300, Short.MAX_VALUE)
        );

        pack();
    }// </editor-fold>//GEN-END:initComponents

    /**
     * @param args the command line arguments
     */
    public static void main(String args[]) {
        /* Set the Nimbus look and feel */
        //<editor-fold defaultstate="collapsed" desc=" Look and feel setting code (optional) ">
        /* If Nimbus (introduced in Java SE 6) is not available, stay with the default look and feel.
         * For details see http://download.oracle.com/javase/tutorial/uiswing/lookandfeel/plaf.html 
         */
        try {
            for (javax.swing.UIManager.LookAndFeelInfo info : javax.swing.UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    javax.swing.UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (ReflectiveOperationException | javax.swing.UnsupportedLookAndFeelException ex) {
            logger.log(java.util.logging.Level.SEVERE, null, ex);
        }
        //</editor-fold>

        /* Create and display the form */
        java.awt.EventQueue.invokeLater(() -> new XacMinhAnh().setVisible(true));
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    // End of variables declaration//GEN-END:variables

}
