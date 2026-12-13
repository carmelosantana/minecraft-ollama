package org.xpfarm.ollama.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.xpfarm.ollama.api.models.ChatMessage;

final class ChatSessionTest {

    @Test
    void historyIsTrimmedToMaxOnInsert() {
        // chat.max_history was loaded but never applied before 0.4.1, so history grew without bound.
        ChatSession session = new ChatSession("s", 4);
        for (int i = 0; i < 10; i++) {
            session.addMessage(ChatMessage.user("m" + i));
        }
        assertEquals(4, session.getMessageCount());
        assertEquals("m6", session.getMessages().get(0).getContent());
        assertEquals("m9", session.getMessages().get(3).getContent());
    }

    @Test
    void loweringTheLimitTrimsAnOpenSession() {
        ChatSession session = new ChatSession("s", 10);
        for (int i = 0; i < 6; i++) {
            session.addMessage(ChatMessage.user("m" + i));
        }
        session.setMaxHistory(2);
        assertEquals(2, session.getMessageCount());
        assertEquals("m4", session.getMessages().get(0).getContent());
    }
}
