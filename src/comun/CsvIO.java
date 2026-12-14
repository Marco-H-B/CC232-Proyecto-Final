/*
 * CC-232 G02 - Utilidades de entrada/salida (permitidas por el reglamento, sección 2).
 * Lectura de líneas, escritura de archivos, formato decimal y huella SHA-256.
 * No contiene estructuras de datos del núcleo.
 */
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public class CsvIO {
    // Lee todas las líneas del archivo (sin saltos de línea). Lanza IOException si no se puede leer.
    static String[] readLines(String path) throws IOException {
        String[] lines = new String[16];
        int n = 0;
        BufferedReader in = new BufferedReader(new FileReader(path, StandardCharsets.UTF_8));
        try {
            String line;
            while ((line = in.readLine()) != null) {
                if (n == lines.length) {
                    String[] bigger = new String[2 * n];
                    for (int i = 0; i < n; i++) bigger[i] = lines[i];
                    lines = bigger;
                }
                lines[n++] = line;
            }
        } finally {
            in.close();
        }
        String[] out = new String[n];
        for (int i = 0; i < n; i++) out[i] = lines[i];
        return out;
    }

    // Abre un archivo para escritura y crea las carpetas que falten.
    static PrintWriter writer(String path) throws IOException {
        File file = new File(path);
        File parent = file.getAbsoluteFile().getParentFile();
        if (parent != null) parent.mkdirs();
        return new PrintWriter(new BufferedWriter(new FileWriter(file, StandardCharsets.UTF_8)));
    }

    static boolean exists(String path) {
        return new File(path).isFile();
    }

    // Formato decimal fijo con punto, independiente del idioma del sistema.
    static String fmt(double x, int digits) {
        if (Double.isNaN(x)) return "NA";
        long scale = 1;
        for (int i = 0; i < digits; i++) scale *= 10;
        long v = Math.round(Math.abs(x) * scale);
        String sign = (x < 0 && v != 0) ? "-" : "";
        String frac = Long.toString(v % scale);
        while (frac.length() < digits) frac = "0" + frac;
        return digits == 0 ? sign + (v / scale) : sign + (v / scale) + "." + frac;
    }

    // Huella SHA-256 en hexadecimal (para registrar entradas y configuración).
    static String sha256(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return hex(md.digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }

    static String sha256(String text) {
        return sha256(text.getBytes(StandardCharsets.UTF_8));
    }

    static String sha256File(String path) throws IOException {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            InputStream in = new FileInputStream(path);
            try {
                byte[] buffer = new byte[1 << 16];
                int read;
                while ((read = in.read(buffer)) > 0) md.update(buffer, 0, read);
            } finally {
                in.close();
            }
            return hex(md.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }

    private static String hex(byte[] bytes) {
        StringBuilder out = new StringBuilder();
        String digits = "0123456789abcdef";
        for (byte b : bytes) {
            out.append(digits.charAt((b >> 4) & 15)).append(digits.charAt(b & 15));
        }
        return out.toString();
    }
}
