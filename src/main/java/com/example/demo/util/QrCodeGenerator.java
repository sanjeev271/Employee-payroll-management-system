package com.example.demo.util;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.client.j2se.MatrixToImageWriter;

import java.io.File;
import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Path;

public class QrCodeGenerator {

    public static void generateQRCode(String text, String filePath) throws WriterException, IOException {
        // Ensure the directory exists
        File file = new File(filePath);
        File parentDir = file.getParentFile();

        if (parentDir != null && !parentDir.exists()) {
            boolean created = parentDir.mkdirs();
            if (!created) {
                throw new IOException("Failed to create directory: " + parentDir.getAbsolutePath());
            }
        }

        // Generate QR code
        QRCodeWriter qrCodeWriter = new QRCodeWriter();
        BitMatrix bitMatrix = qrCodeWriter.encode(text, BarcodeFormat.QR_CODE, 300, 300);

        Path path = FileSystems.getDefault().getPath(filePath);
        MatrixToImageWriter.writeToPath(bitMatrix, "PNG", path);

        System.out.println("✅ QR code generated successfully at: " + path.toAbsolutePath());
    }

    /**
     * Helper method to generate QR codes in a default folder relative to the project.
     *
     * @param text       The text/URL for the QR code
     * @param fileName   The file name for the QR code (e.g., "employee_1.png")
     * @return full path to the generated QR code
     * @throws WriterException
     * @throws IOException
     */
    public static String generateQRCodeInDefaultFolder(String text, String fileName) throws WriterException, IOException {
        String baseDir = System.getProperty("user.dir") + File.separator + "qrcodes" + File.separator;
        String fullPath = baseDir + fileName;
        generateQRCode(text, fullPath);
        return fullPath;
    }
}
