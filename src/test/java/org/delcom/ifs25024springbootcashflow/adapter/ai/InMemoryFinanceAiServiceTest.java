package org.delcom.ifs25024springbootcashflow.adapter.ai;

import org.delcom.ifs25024springbootcashflow.domain.exception.AiServiceException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InMemoryFinanceAiServiceTest {

    private final InMemoryFinanceAiService service = new InMemoryFinanceAiService();

    @Test
    void returnsFixedAnswer() throws Exception {
        assertEquals(2, service.generateTransactions("apa saja").size());
    }

    @Test
    void failsWhenPromptAsksForFailure() {
        assertEquals("Layanan AI simulasi gagal",
                assertThrows(AiServiceException.class, () -> service.generateTransactions("Pasti Gagal")).getMessage());
    }
}
