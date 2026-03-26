package manager.integration;

import manager.model.User;
import manager.model.Transaction;
import manager.model.Category;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.*;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FinanceIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @LocalServerPort
    private int port;

    @Test
    void fullWorkflow_createUser_addTransaction_getTransactions() {

        String baseUrl = "http://localhost:" + port + "/api/users";

        // 1. Create user
        User user = new User();
        user.setName("Alice");
        user.setMonthlyBudgetLimit(1000.0);

        ResponseEntity<User> userResponse =
                restTemplate.postForEntity(baseUrl, user, User.class);

        assertEquals(HttpStatus.OK, userResponse.getStatusCode());
        Long userId = userResponse.getBody().getId();

        // 2. Add transaction
        Transaction transaction = new Transaction();
        transaction.setAmount(100.0);
        transaction.setCategory(Category.FOOD);
        transaction.setDate(LocalDate.now());
        transaction.setDescription("Groceries");

        ResponseEntity<String> txResponse =
                restTemplate.postForEntity(
                        baseUrl + "/" + userId + "/transactions",
                        transaction,
                        String.class
                );

        assertEquals(HttpStatus.CREATED, txResponse.getStatusCode());

        // 3. Get transactions
        ResponseEntity<String> getResponse =
                restTemplate.getForEntity(
                        baseUrl + "/" + userId + "/transactions",
                        String.class
                );

        assertEquals(HttpStatus.OK, getResponse.getStatusCode());
        assertTrue(getResponse.getBody().contains("Groceries"));
    }
    
    @Test
    void addTransaction_exceedsBudget_returns400() {

        String baseUrl = "http://localhost:" + port + "/api/users";

        // 1. Create user with low budget
        User user = new User();
        user.setName("Bob");
        user.setMonthlyBudgetLimit(200.0);

        ResponseEntity<User> userResponse =
                restTemplate.postForEntity(baseUrl, user, User.class);

        assertEquals(HttpStatus.OK, userResponse.getStatusCode());
        Long userId = userResponse.getBody().getId();

        // 2. Add first transaction (within budget)
        Transaction t1 = new Transaction();
        t1.setAmount(150.0);
        t1.setCategory(Category.FOOD);
        t1.setDate(LocalDate.now());
        t1.setDescription("Initial expense");

        ResponseEntity<String> firstResponse =
                restTemplate.postForEntity(
                        baseUrl + "/" + userId + "/transactions",
                        t1,
                        String.class
                );

        assertEquals(HttpStatus.CREATED, firstResponse.getStatusCode());

        // 3. Add second transaction (exceeds budget)
        Transaction t2 = new Transaction();
        t2.setAmount(100.0); // 150 + 100 = 250 > 200
        t2.setCategory(Category.FOOD);
        t2.setDate(LocalDate.now());
        t2.setDescription("Exceeds budget");

        ResponseEntity<String> secondResponse =
                restTemplate.postForEntity(
                        baseUrl + "/" + userId + "/transactions",
                        t2,
                        String.class
                );

        // 4. Assert HTTP 400 response
        assertEquals(HttpStatus.BAD_REQUEST, secondResponse.getStatusCode());

        assertTrue(secondResponse.getBody().contains("exceeds monthly budget"));
    }
}