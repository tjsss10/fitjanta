package com.fitjanta;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MailKeyTest {

    @Test
    void acceptsPlainAndWrappedKeys() throws Exception {
        var m = com.fitjanta.service.MailService.class.getDeclaredMethod("normaliseKey", String.class);
        m.setAccessible(true);
        String plain = "xkeysib-abc123-XYZ";
        String wrapped = Base64.getEncoder().encodeToString(("{\"api_key\":\"" + plain + "\"}").getBytes(StandardCharsets.UTF_8));
        assertEquals(plain, m.invoke(null, plain));
        assertEquals(plain, m.invoke(null, "  " + wrapped + "\n"));
        assertEquals("", m.invoke(null, (Object) null));
    }
}
