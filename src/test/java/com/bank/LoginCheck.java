
package com.bank;

import com.bank.model.User;
import com.bank.service.AuthService;

import java.util.Optional;
import java.util.Arrays;

public class LoginCheck {

    public static void main(String[] args) throws Exception {

        AuthService authService = new AuthService();

        char[] password = "Admin@12345".toCharArray();

        try {
            Optional<User> result =
                    authService.authenticate("admin", password);

            if (result.isPresent()) {
                System.out.println("SUCCESS: Login successful.");
                System.out.println("Username: "
                        + result.get().username());
                System.out.println("Role: "
                        + result.get().role());
            } else {
                System.out.println("FAILED: Invalid username or password.");
            }

        } finally {
            Arrays.fill(password, '\0');
        }
    }
}
