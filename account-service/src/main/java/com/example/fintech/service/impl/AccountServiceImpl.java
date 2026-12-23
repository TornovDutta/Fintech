package com.example.fintech.service.impl;

import com.example.fintech.dto.AccountRequest;
import com.example.fintech.model.Account;
import com.example.fintech.repository.AccountRepository;
import com.example.fintech.service.AccountService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Default implementation of {@link AccountService}.
 */
@Service
@RequiredArgsConstructor
public class AccountServiceImpl implements AccountService {

    private final AccountRepository accountRepository;

    @Override
    public Account createAccount(AccountRequest request) {
        Account account = Account.builder()
                .customerName(request.getCustomerName())
                .accountNumber(generateAccountNumber())
                .balance(request.getInitialBalance())
                .currency(request.getCurrency())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        return accountRepository.save(account);
    }

    @Override
    public Account getAccount(String id) {
        return accountRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Account not found with ID: " + id));
    }

    @Override
    public List<Account> getAllAccounts() {
        return accountRepository.findAll();
    }

    @Override
    public BigDecimal getBalance(String id) {
        return getAccount(id).getBalance();
    }

    @Override
    public String getCurrency(String id) {
        return getAccount(id).getCurrency();
    }

    @Override
    @Transactional
    public void updateBalance(String id, BigDecimal amount) {
        Account account = getAccount(id);
        account.setBalance(account.getBalance().add(amount));
        account.setUpdatedAt(LocalDateTime.now());
        accountRepository.save(account);
    }

    private String generateAccountNumber() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
    }
}
