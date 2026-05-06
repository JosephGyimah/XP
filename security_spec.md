# XP Security Specification

## Data Invariants
- An expense must have a valid amount (number, > 0).
- An expense must belong to the user who created it (userId == request.auth.uid).
- An expense category must be a string and within a reasonable length.
- A budget must have a valid amount (number, >= 0).
- A budget must belong to the user (userId == request.auth.uid).
- User profile data can only be read/written by the owner.

## The Dirty Dozen Payloads (Targeting Exploits)

1. **Identity Spoofing (Create Expense)**:
   ```json
   { "amount": 100, "category": "Food", "userId": "ANOTHER_USER_ID", "date": "...", "createdAt": "..." }
   ```
   *Expected: Denied (userId must match auth.uid)*

2. **Privilege Escalation (Update Budget)**:
   ```json
   { "amount": 99999, "userId": "OWNER_ID", "category": "Food" }
   ```
   *Sent by someone who is NOT the owner.*
   *Expected: Denied (Only owner can update)*

3. **Value Poisoning (Negative Amount)**:
   ```json
   { "amount": -500, "category": "Salary", "userId": "MY_ID", ... }
   ```
   *Expected: Denied (Amount must be > 0)*

4. **Resource Poisoning (Massive Category Name)**:
   ```json
   { "amount": 10, "category": "A".repeat(2000), "userId": "MY_ID", ... }
   ```
   *Expected: Denied (Category string size limit)*

5. **State Shortcut (Omitting Fields)**:
   ```json
   { "amount": 50 } 
   ```
   *Expected: Denied (Missing required fields: category, userId, etc)*

6. **Timestamp Spoofing**:
   ```json
   { "amount": 10, "category": "Food", "userId": "MY_ID", "createdAt": "2000-01-01T00:00:00Z" }
   ```
   *Expected: Denied (createdAt must be request.time)*

7. **Cross-User Data Leak (List Expenses)**:
   *Querying /users/USER_A/expenses while logged in as USER_B.*
   *Expected: Denied*

8. **Shadow Field Injection**:
   ```json
   { "amount": 10, "category": "Food", "userId": "MY_ID", "isAdmin": true }
   ```
   *Expected: Denied (Strict key validation)*

9. **ID Poisoning**:
   *Creating a document with ID: "................................................"*
   *Expected: Denied (isValidId check)*

10. **Budget Overwrite of Someone Else's Category**:
    *Updating /users/USER_A/budgets/Food while logged in as USER_B.*
    *Expected: Denied*

11. **Type Mismatch (Amount as String)**:
    ```json
    { "amount": "100", "category": "Food", "userId": "MY_ID", ... }
    ```
    *Expected: Denied (Amount must be number)*

12. **Immutable Field Change (userId)**:
    *Updating an existing expense and changing the `userId`.*
    *Expected: Denied*

## Test Runner
Testing will be performed via iterative analysis and ESLint.
