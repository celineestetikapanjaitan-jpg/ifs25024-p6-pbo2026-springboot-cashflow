package org.delcom.ifs25024springbootcashflow.usecase;

import org.delcom.ifs25024springbootcashflow.adapter.ai.InMemoryFinanceAiService;
import org.delcom.ifs25024springbootcashflow.adapter.repository.TransactionRepository;
import org.delcom.ifs25024springbootcashflow.domain.entity.AiGeneratedTransaction;
import org.delcom.ifs25024springbootcashflow.domain.entity.Transaction;
import org.delcom.ifs25024springbootcashflow.domain.entity.TransactionType;
import org.delcom.ifs25024springbootcashflow.domain.exception.AiServiceException;
import org.delcom.ifs25024springbootcashflow.domain.exception.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FinanceAiUseCaseTest {

    private static final int ME = 1;

    private FinanceUseCase finance;
    private FinanceAiUseCase useCase;

    @BeforeEach
    void setUp() {
        finance = new FinanceUseCase(new TransactionRepository());
        useCase = new FinanceAiUseCase(new InMemoryFinanceAiService(), finance);
    }

    @Test
    void generateReturnsProposalsWithoutSaving() throws Exception {
        List<AiGeneratedTransaction> items = useCase.generate("  gaji dan makan  ");

        assertEquals(2, items.size());
        assertEquals(TransactionType.INCOME, items.get(0).type());
        assertTrue(finance.getTransactions(ME).isEmpty());
    }

    @Test
    void generateRejectsBlankPromptAndPropagatesAiFailure() {
        assertEquals("Deskripsi transaksi tidak boleh kosong",
                assertThrows(ValidationException.class, () -> useCase.generate(null)).getMessage());
        assertThrows(ValidationException.class, () -> useCase.generate("   "));
        assertThrows(AiServiceException.class, () -> useCase.generate("ini akan GAGAL"));
    }

    @Test
    void saveGeneratedStoresIncomeAndExpenseForUser() throws Exception {
        List<Transaction> saved = useCase.saveGenerated(ME, useCase.generate("apa saja"));

        assertEquals(2, saved.size());
        assertEquals(5_000_000L - 25_000L, finance.getBalance(ME));
        assertEquals(2, finance.getTransactions(ME).size());
    }

    @Test
    void saveGeneratedRejectsEmptyAndInvalidItemsWithoutPartialSave() {
        assertThrows(ValidationException.class, () -> useCase.saveGenerated(ME, null));
        assertThrows(ValidationException.class, () -> useCase.saveGenerated(ME, List.of()));
        assertThrows(ValidationException.class, () -> useCase.saveGenerated(ME, List.of(
                new AiGeneratedTransaction("Valid", 10L, TransactionType.INCOME),
                new AiGeneratedTransaction("", 10L, TransactionType.EXPENSE))));
        assertTrue(finance.getTransactions(ME).isEmpty());
    }
}
