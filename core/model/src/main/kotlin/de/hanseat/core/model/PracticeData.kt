package de.hanseat.core.model

/**
 * §2.3.7: the reserved-prefix convention marking a customer (and transitively, via that
 * customer, its invoices and payments) as practice/test data rather than a real business
 * relationship. This is the single source of truth — there is deliberately no separate stored
 * flag, so renaming a customer out of this prefix is itself how a user "promotes" it to real data.
 */
const val PRACTICE_DATA_NAME_PREFIX: String = "Testkunde – "

fun isPracticeDataCustomerName(name: String): Boolean = name.startsWith(PRACTICE_DATA_NAME_PREFIX)

fun Customer.isPracticeData(): Boolean = isPracticeDataCustomerName(name)
