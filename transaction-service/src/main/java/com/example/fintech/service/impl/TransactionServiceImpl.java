package com.example.fintech.service.impl;

import com.example.fintech.client.AccountClient;
import com.example.fintech.dto.TransferRequest;
import com.example.fintech.model.Transaction;
import com.example.fintech.repository.TransactionRepository;
import com.example.fintech.service.TransactionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Default implementation of {@link TransactionService}.
 */
@Service
@RequiredArgsConstructor
public class TransactionServiceImpl implements TransactionService {

    private final AccountClient accountClient;
    private final TransactionRepository transactionRepository;

    @Override
    public Transaction transfer(TransferRequest request) {
        String sourceCurrency = accountClient.getCurrency(request.getSourceAccountId());
        String destCurrency = accountClient.getCurrency(request.getDestinationAccountId());

        if (!sourceCurrency.equals(destCurrency)) {
            throw new RuntimeException("Cross-currency transfers are not supported yet");
        }

        BigDecimal balance = accountClient.getBalance(request.getSourceAccountId());
        if (balance.compareTo(request.getAmount()) < 0) {
            throw new RuntimeException("Insufficient balance");
        }

        // Update balances via Feign
        accountClient.updateBalance(request.getSourceAccountId(), request.getAmount().negate());
        accountClient.updateBalance(request.getDestinationAccountId(), request.getAmount());

        // Record transaction
        Transaction transaction = Transaction.builder()
                .sourceAccountId(request.getSourceAccountId())
                .destinationAccountId(request.getDestinationAccountId())
                .amount(request.getAmount())
                .currency(sourceCurrency)
                .transactionType("TRANSFER")
                .status("COMPLETED")
                .timestamp(LocalDateTime.now())
                .build();

        return transactionRepository.save(transaction);
    }

    @Override
    public List<Transaction> getAccountTransactions(String accountId) {
        return transactionRepository.findBySourceAccountIdOrDestinationAccountId(accountId, accountId);
    }
}
