package org.delcom.ifs25024springbootcashflow.domain.entity;

/**
 * Hasil transaksi yang dihasilkan AI dan belum disimpan.
 * Berupa record agar tidak berubah (immutable) selama dipratinjau pengguna.
 */
public record AiGeneratedTransaction(String description, long amount, TransactionType type) {
}
