package org.delcom.ifs25024springbootcashflow.domain.repository;

import org.delcom.ifs25024springbootcashflow.domain.entity.AiGeneratedTransaction;
import org.delcom.ifs25024springbootcashflow.domain.exception.AiServiceException;

import java.util.List;

/** Port layanan AI yang mengubah deskripsi bebas menjadi daftar transaksi. */
public interface IFinanceAiService {
    /** Menghasilkan daftar transaksi dari prompt; tidak pernah mengembalikan daftar kosong. */
    List<AiGeneratedTransaction> generateTransactions(String prompt) throws AiServiceException;
}
