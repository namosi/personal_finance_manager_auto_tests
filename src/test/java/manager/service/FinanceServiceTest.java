package manager.service;

import manager.dto.TransactionDTO;
import manager.dto.UserDTO;
import manager.exceptions.BudgetExceededException;
import manager.exceptions.ResourceNotFoundException;
import manager.model.Transaction;
import manager.model.User;
import manager.repository.TransactionRepository;
import manager.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FinanceServiceTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private FinanceService financeService;

    // ---------- 1. Successful transaction (no budget limit) ----------
    @Test
    void addTransaction_noBudgetLimit_success() {
        Long userId = 1L;

        User user = new User();
        user.setId(userId);
        user.setMonthlyBudgetLimit(null);

        Transaction transaction = new Transaction();
        transaction.setAmount(100.0);
        transaction.setDate(LocalDate.now());

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(transactionRepository.save(any(Transaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TransactionDTO result = financeService.addTransaction(userId, transaction);

        assertNotNull(result);
        assertEquals(100.0, result.getAmount());
        verify(transactionRepository).save(transaction);
    }

    // ---------- 2. Successful transaction within budget ----------
    @Test
    void addTransaction_withinBudget_success() {
        Long userId = 1L;

        User user = new User();
        user.setId(userId);
        user.setMonthlyBudgetLimit(500.0);

        Transaction transaction = new Transaction();
        transaction.setAmount(100.0);
        transaction.setDate(LocalDate.now());

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        // Existing monthly total = 200
        when(transactionRepository.findByUserIdAndDateBetween(
                eq(userId),
                any(),
                any(),
                eq(Pageable.unpaged())
        )).thenReturn(new PageImpl<>(Collections.singletonList(createTransaction(200.0))));

        when(transactionRepository.save(any(Transaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TransactionDTO result = financeService.addTransaction(userId, transaction);

        assertNotNull(result);
        assertEquals(100.0, result.getAmount());
    }
    
    @Test
    void addTransaction_exactBudgetLimit_success() {
        Long userId = 1L;

        User user = new User();
        user.setId(userId);
        user.setMonthlyBudgetLimit(300.0);

        Transaction transaction = new Transaction();
        transaction.setAmount(100.0);
        transaction.setDate(LocalDate.now());

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        // Existing total = 200 → 200 + 100 = 300 (exactly the limit)
        when(transactionRepository.findByUserIdAndDateBetween(
                eq(userId),
                any(),
                any(),
                eq(Pageable.unpaged())
        )).thenReturn(
                new PageImpl<>(java.util.List.of(
                        createTransaction(120.0),
                        createTransaction(80.0)
                ))
        );

        when(transactionRepository.save(any(Transaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TransactionDTO result = financeService.addTransaction(userId, transaction);

        assertNotNull(result);
        assertEquals(100.0, result.getAmount());
    }
    

    // ---------- 3. Exceeds budget ----------
    @Test
    void addTransaction_exceedsBudget_throwsException() {
        Long userId = 1L;

        User user = new User();
        user.setId(userId);
        user.setMonthlyBudgetLimit(300.0);

        Transaction transaction = new Transaction();
        transaction.setAmount(150.0);
        transaction.setDate(LocalDate.now());

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        // Existing monthly total = 200 → 200 + 150 = 350 > 300
        when(transactionRepository.findByUserIdAndDateBetween(
                eq(userId),
                any(),
                any(),
                eq(Pageable.unpaged())
        )).thenReturn(new PageImpl<>(Collections.singletonList(createTransaction(200.0))));

        assertThrows(BudgetExceededException.class,
                () -> financeService.addTransaction(userId, transaction));

        verify(transactionRepository, never()).save(any());
    }
    
    

    // ---------- 4. User not found ----------
    @Test
    void addTransaction_userNotFound_throwsException() {
        Long userId = 1L;

        Transaction transaction = new Transaction();
        transaction.setAmount(100.0);
        transaction.setDate(LocalDate.now());

        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> financeService.addTransaction(userId, transaction));

        verify(transactionRepository, never()).save(any());
    }
    
    // ---------- 5. Update User ----------
    @Test
    void updateUser_success() {
        Long userId = 1L;

        User existing = new User();
        existing.setId(userId);

        UserDTO dto = new UserDTO();
        dto.setName("Updated");
        dto.setMonthlyBudgetLimit(1000.0);

        when(userRepository.findById(userId)).thenReturn(Optional.of(existing));
        when(userRepository.save(any())).thenReturn(existing);

        User result = financeService.updateUser(userId, dto);

        assertEquals("Updated", result.getName());
    }
    
    // ---------- 6. Delete User ----------
    @Test
    void deleteUser_success() {
        Long userId = 1L;

        User user = new User();
        user.setId(userId);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        financeService.deleteUser(userId);

        verify(userRepository).delete(user);
    }
    
    // ---------- 6. Get User By ID ----------
    @Test
    void getUserById_success() {
        Long userId = 1L;

        User user = new User();
        user.setId(userId);
        user.setName("Alice");

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        UserDTO result = financeService.getUserById(userId);

        assertEquals("Alice", result.getName());
    }
    
    @Test
    void addTransaction_withBudget_noPreviousTransactions_success() {
        Long userId = 1L;

        User user = new User();
        user.setId(userId);
        user.setMonthlyBudgetLimit(500.0);

        Transaction transaction = new Transaction();
        transaction.setAmount(150.0);
        transaction.setDate(LocalDate.now());

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        // No previous transactions in the current month
        when(transactionRepository.findByUserIdAndDateBetween(
                eq(userId),
                any(),
                any(),
                eq(Pageable.unpaged())
        )).thenReturn(new PageImpl<>(Collections.emptyList()));

        when(transactionRepository.save(any(Transaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TransactionDTO result = financeService.addTransaction(userId, transaction);

        assertNotNull(result);
        assertEquals(150.0, result.getAmount());
    }

    // ---------- Helper ----------
    private Transaction createTransaction(double amount) {
        Transaction t = new Transaction();
        t.setAmount(amount);
        t.setDate(LocalDate.now());
        return t;
    }
}