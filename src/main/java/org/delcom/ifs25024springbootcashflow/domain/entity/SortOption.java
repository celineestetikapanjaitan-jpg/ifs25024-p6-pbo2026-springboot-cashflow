package org.delcom.ifs25024springbootcashflow.domain.entity;

import java.util.Comparator;

/**
 * Kriteria pengurutan transaksi. Setiap opsi membawa comparator-nya sendiri
 * sehingga aturan pengurutan terpusat di domain.
 */
public enum SortOption {
    /** Transaksi terbaru lebih dulu (default). */
    NEWEST_FIRST(Comparator.comparing(Transaction::getCreatedAt).thenComparingInt(Transaction::getId).reversed()),

    /** Transaksi terlama lebih dulu. */
    OLDEST_FIRST(Comparator.comparing(Transaction::getCreatedAt).thenComparingInt(Transaction::getId)),

    /** Jumlah dari yang terkecil. */
    AMOUNT_ASC(Comparator.comparingLong(Transaction::getAmount)),

    /** Jumlah dari yang terbesar. */
    AMOUNT_DESC(Comparator.comparingLong(Transaction::getAmount).reversed()),

    /** Pemasukan ditampilkan lebih dulu. */
    INCOME_FIRST(Comparator.comparing(Transaction::getType)),

    /** Pengeluaran ditampilkan lebih dulu. */
    EXPENSE_FIRST(Comparator.comparing(Transaction::getType).reversed());

    private final Comparator<Transaction> comparator;

    SortOption(Comparator<Transaction> comparator) {
        this.comparator = comparator;
    }

    /** Mengembalikan comparator yang sesuai dengan opsi ini. */
    public Comparator<Transaction> comparator() {
        return comparator;
    }
}
