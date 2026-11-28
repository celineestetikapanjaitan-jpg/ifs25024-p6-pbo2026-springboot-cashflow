package org.delcom.ifs25024springbootcashflow.domain.entity;

/** Filter tipe transaksi untuk daftar: semua, hanya pemasukan, atau hanya pengeluaran. */
public enum TransactionTypeFilter {
    ALL(null),
    INCOME(TransactionType.INCOME),
    EXPENSE(TransactionType.EXPENSE);

    private final TransactionType type;

    TransactionTypeFilter(TransactionType type) {
        this.type = type;
    }

    /** True bila transaksi lolos filter ini. */
    public boolean matches(Transaction transaction) {
        return type == null || transaction.getType() == type;
    }
}
