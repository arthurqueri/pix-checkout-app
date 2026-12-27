package tech.arthurhenrique.pixcheckout.charge;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Locale;

/**
 * Gera o payload BR Code (EMV-QRCPS) do PIX estático ("copia e cola"),
 * seguindo o Manual de Padrões para Iniciação do PIX do Banco Central.
 */
final class BrCode {

    private BrCode() {
    }

    static String payload(String pixKey, String description, long amountCents,
                          String receiverName, String receiverCity, String txid) {
        String merchantAccount = field("00", "BR.GOV.BCB.PIX")
                + field("01", pixKey)
                + (description == null || description.isBlank()
                        ? ""
                        : field("02", truncate(normalize(description), 72)));

        String body = field("00", "01")                                  // Payload Format Indicator
                + field("26", merchantAccount)                            // Merchant Account Information (PIX)
                + field("52", "0000")                                     // Merchant Category Code
                + field("53", "986")                                      // Moeda: BRL
                + field("54", formatAmount(amountCents))                  // Valor
                + field("58", "BR")                                       // País
                + field("59", truncate(normalize(receiverName), 25))      // Nome do recebedor
                + field("60", truncate(normalize(receiverCity), 15))      // Cidade do recebedor
                + field("62", field("05", txid));                         // Additional Data (txid)

        String withCrcMarker = body + "6304";
        return withCrcMarker + crc16(withCrcMarker);
    }

    /** Campo EMV TLV: id (2) + tamanho (2, zero-padded) + valor. */
    private static String field(String id, String value) {
        return id + String.format("%02d", value.length()) + value;
    }

    private static String formatAmount(long amountCents) {
        return String.format(Locale.ROOT, "%d.%02d", amountCents / 100, amountCents % 100);
    }

    /** Remove acentos e sobe para maiúsculas, como exige o padrão BR Code. */
    static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toUpperCase(Locale.ROOT)
                .trim();
    }

    private static String truncate(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max);
    }

    /** CRC16-CCITT (polinômio 0x1021, valor inicial 0xFFFF), em hex maiúsculo. */
    static String crc16(String data) {
        int crc = 0xFFFF;
        for (byte b : data.getBytes(StandardCharsets.UTF_8)) {
            crc ^= (b & 0xFF) << 8;
            for (int i = 0; i < 8; i++) {
                crc = (crc & 0x8000) != 0 ? (crc << 1) ^ 0x1021 : crc << 1;
                crc &= 0xFFFF;
            }
        }
        return String.format("%04X", crc);
    }
}
