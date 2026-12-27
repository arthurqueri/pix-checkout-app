package tech.arthurhenrique.pixcheckout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ChargeApiIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    private JsonNode createCharge(long amountCents) throws Exception {
        String body = """
                {"pixKey":"arthur@example.com","receiverName":"Arthur Henrique",
                 "receiverCity":"São Luís","description":"Pedido 42","amountCents":%d}
                """.formatted(amountCents);
        String response = mockMvc.perform(post("/api/charges")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response);
    }

    @Test
    void createsChargeWithValidBrCodePayloadAndCrc() throws Exception {
        JsonNode charge = createCharge(2500);

        assertThat(charge.get("status").asText()).isEqualTo("PENDING");
        String payload = charge.get("payload").asText();
        assertThat(payload).contains("BR.GOV.BCB.PIX")
                .contains("arthur@example.com")
                .contains("540525.00")          // campo 54: valor 25.00
                .contains("ARTHUR HENRIQUE")
                .contains("SAO LUIS");          // acento removido

        // CRC16 dos últimos 4 caracteres confere com o restante do payload
        String withoutCrc = payload.substring(0, payload.length() - 4);
        String crc = payload.substring(payload.length() - 4);
        assertThat(crc).isEqualTo(crc16(withoutCrc));
    }

    @Test
    void webhookConfirmsPaymentAndIsIdempotent() throws Exception {
        JsonNode charge = createCharge(1000);
        String txid = charge.get("txid").asText();
        String webhook = """
                {"txid":"%s","endToEndId":"E12345678202612270001"}
                """.formatted(txid);

        mockMvc.perform(post("/api/webhooks/pix")
                        .contentType(MediaType.APPLICATION_JSON).content(webhook))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.paidAt").isNotEmpty());

        // Reenvio do mesmo webhook (PSP faz retry): continua PAID, sem erro nem duplicação
        mockMvc.perform(post("/api/webhooks/pix")
                        .contentType(MediaType.APPLICATION_JSON).content(webhook))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.endToEndId").value("E12345678202612270001"));

        mockMvc.perform(get("/api/charges/" + charge.get("id").asText()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));
    }

    @Test
    void unknownChargeReturns404() throws Exception {
        mockMvc.perform(get("/api/charges/" + UUID.randomUUID()))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/webhooks/pix")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"txid":"naoexiste","endToEndId":"E123"}
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void invalidAmountReturns400() throws Exception {
        String body = """
                {"pixKey":"arthur@example.com","receiverName":"Arthur",
                 "receiverCity":"São Luís","amountCents":0}
                """;
        mockMvc.perform(post("/api/charges")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.amountCents").exists());
    }

    @Test
    void listsChargesNewestFirst() throws Exception {
        createCharge(500);
        mockMvc.perform(get("/api/charges"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].amountCents").value(500));
    }

    /** Implementação independente do CRC16-CCITT para conferir o payload. */
    private static String crc16(String data) {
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
