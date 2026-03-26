package manager.controller;


import manager.dto.TransactionDTO;
import manager.exceptions.BudgetExceededException;
import manager.model.User;
import manager.service.FinanceService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.time.LocalDate;
import manager.model.Category;
import java.util.List;
import org.springframework.data.domain.PageImpl;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

@WebMvcTest(FinanceController.class)
class FinanceControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private FinanceService financeService;

    @Test
    void createUser_validRequest_returnsUser() throws Exception {
        User user = new User();
        user.setId(1L);
        user.setName("Alice");
        user.setMonthlyBudgetLimit(1500.0);

        when(financeService.createUser(any(User.class))).thenReturn(user);

        String requestJson = """
                {
                    "name": "Alice",
                    "monthlyBudgetLimit": 1500.0
                }
                """;

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Alice"));
    }
    
    @Test
    void addTransaction_validRequest_returnsCreated() throws Exception {
        Long userId = 1L;

        String requestJson = """
            {
                "amount": 100.0,
                "category": "FOOD",
                "date": "2024-01-10",
                "description": "Groceries"
            }
            """;

        when(financeService.addTransaction(eq(userId), any()))
                .thenReturn(new TransactionDTO(100.0, Category.FOOD, LocalDate.parse("2024-01-10"), "Groceries"));

        mockMvc.perform(post("/api/users/{userId}/transactions", userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amount").value(100.0));
    }
    
    @Test
    void getTransactions_returnsPagedResult() throws Exception {
        Long userId = 1L;

        TransactionDTO dto = new TransactionDTO(100.0, Category.FOOD, LocalDate.now(), "Test");

        when(financeService.getUserTransactions(eq(userId), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(dto)));

        mockMvc.perform(get("/api/users/{userId}/transactions", userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].amount").value(100.0));
    }
    
    @Test
    void addTransaction_budgetExceeded_returnsBadRequest() throws Exception {
        Long userId = 1L;

        String requestJson = """
            {
                "amount": 500.0,
                "category": "FOOD",
                "date": "2024-01-10",
                "description": "Big expense"
            }
            """;

        when(financeService.addTransaction(eq(userId), any()))
                .thenThrow(new BudgetExceededException("Budget exceeded"));

        mockMvc.perform(post("/api/users/{userId}/transactions", userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Budget exceeded"));
    }
}