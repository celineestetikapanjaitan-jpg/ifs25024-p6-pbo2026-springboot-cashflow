package org.delcom.ifs25024springbootcashflow.adapter.ai;

import org.delcom.ifs25024springbootcashflow.domain.entity.AiGeneratedTransaction;
import org.delcom.ifs25024springbootcashflow.domain.entity.TransactionType;
import org.delcom.ifs25024springbootcashflow.domain.exception.AiServiceException;
import org.delcom.ifs25024springbootcashflow.domain.repository.IFinanceAiService;

import java.util.List;

/**
 * Implementasi AI palsu untuk unit test dan demo tanpa jaringan.
 * Selalu menghasilkan jawaban tetap; prompt berisi "gagal" memicu kegagalan.
 */
public class InMemoryFinanceAiService implements IFinanceAiService {
    @Override
    public List<AiGeneratedTransaction> generateTransactions(String prompt) throws AiServiceException {
        if (prompt.toLowerCase().contains("gagal")) {
            throw new AiServiceException("Layanan AI simulasi gagal");
        }
        return List.of(
                new AiGeneratedTransaction("Gaji bulanan", 5_000_000L, TransactionType.INCOME),
                new AiGeneratedTransaction("Makan siang", 25_000L, TransactionType.EXPENSE));
    }
}
