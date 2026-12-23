package com.example.fintech.service;

import com.example.fintech.dto.AccountRequest;
import com.example.fintech.model.Account;

import java.math.BigDecimal;
import java.util.List;

/**
 * Service contract for account management operations.
 */
public interface AccountService {
    Account createAccount(AccountRequest request);
    Account getAccount(String id);
    List<Account> getAllAccounts();
    BigDecimal getBalance(String id);
    String getCurrency(String id);
    void updateBalance(String id, BigDecimal amount);
}
