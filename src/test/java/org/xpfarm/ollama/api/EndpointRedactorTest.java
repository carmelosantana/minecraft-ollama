package org.xpfarm.ollama.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;

final class EndpointRedactorTest {

    @Test
    void removesUserinfoAndQueryValues() {
        assertEquals("https://***@ollama.example.com:8443/proxy?key=***&x=***",
                EndpointRedactor.redact("https://bob:s3cret@ollama.example.com:8443/proxy?key=abc123&x=y#frag"));
    }

    @Test
    void leavesAPlainEndpointAlone() {
        assertEquals("http://localhost:11434", EndpointRedactor.redact("http://localhost:11434"));
        assertEquals("http://localhost:11434/api/chat", EndpointRedactor.redact("http://localhost:11434/api/chat"));
    }

    @Test
    void unparseableInputStillLosesSecrets() {
        String redacted = EndpointRedactor.redact("http://bob:s3cret@bad host/?token=abc");
        assertFalse(redacted.contains("s3cret"), redacted);
        assertFalse(redacted.contains("abc"), redacted);
        assertEquals("", EndpointRedactor.redact(null));
    }
}
