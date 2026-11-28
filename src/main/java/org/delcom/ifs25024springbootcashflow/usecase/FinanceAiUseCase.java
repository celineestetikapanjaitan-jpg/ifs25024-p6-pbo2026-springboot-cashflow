package org.delcom.ifs25024springbootcashflow.usecase;

import org.delcom.ifs25024springbootcashflow.domain.entity.AiGeneratedTransaction;
import org.delcom.ifs25024springbootcashflow.domain.entity.Transaction;
import org.delcom.ifs25024springbootcashflow.domain.entity.TransactionType;
import org.delcom.ifs25024springbootcashflow.domain.exception.AiServiceException;
import org.delcom.ifs25024springbootcashflow.domain.exception.ValidationException;
import org.delcom.ifs25024springbootcashflow.domain.repository.IFinanceAiService;

import java.util.ArrayList;
import java.util.List;

/**
 * Use case transaksi hasil AI: meminta layanan AI membuat usulan transaksi,
 * lalu menyimpannya lewat {@link FinanceUseCase} agar validasi dan aturan milik user tetap sama.
 */
public class FinanceAiUseCase {
    private final IFinanceAiService aiService;
    private final FinanceUseCase financeUseCase;

    public FinanceAiUseCase(IFinanceAiService aiService, FinanceUseCase financeUseCase) {
        this.aiService = aiService;
        this.financeUseCase = financeUseCase;
    }

    /** Meminta AI membuat usulan transaksi dari prompt; usulan belum disimpan. */
    public List<AiGeneratedTransaction> generate(String prompt) throws ValidationException, AiServiceException {
        if (prompt == null || prompt.trim().isEmpty()) {
            throw new ValidationException("Deskripsi transaksi tidak boleh kosong");
        }
        return aiService.generateTransactions(prompt.trim());
    }

    /** Menyimpan semua usulan sebagai transaksi milik user dan mengembalikan hasil simpannya. */
    public List<Transaction> saveGenerated(int userId, List<AiGeneratedTransaction> items)
            throws ValidationException {
        if (items == null || items.isEmpty()) {
            throw new ValidationException("Belum ada transaksi hasil AI untuk disimpan");
        }
        for (AiGeneratedTransaction item : items) {
            financeUseCase.validateInput(item.description(), item.amount());
        }
        List<Transaction> saved = new ArrayList<>();
        for (AiGeneratedTransaction item : items) {
            saved.add(item.type() == TransactionType.INCOME
                    ? financeUseCase.addIncome(userId, item.description(), item.amount(), null)
                    : financeUseCase.addExpense(userId, item.description(), item.amount(), null));
        }
        return saved;
    }
}
