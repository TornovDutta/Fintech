package com.example.fintech.service;

import com.example.fintech.dto.TransferRequest;
import com.example.fintech.model.Transaction;

import java.util.List;

/**
 * Service contract for fund transfers and transaction queries.
 */
public interface TransactionService {
    Transaction transfer(TransferRequest request);
    List<Transaction> getAccountTransactions(String accountId);
}
