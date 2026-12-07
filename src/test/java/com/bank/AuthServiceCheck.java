
package com.bank;

import com.bank.service.AuthService;

public class AuthServiceCheck {

    public static void main(String[] args) throws Exception {

        AuthService authService = new AuthService();

        char[] password = "Admin@12345".toCharArray();
        char[] confirmPassword = "Admin@12345".toCharArray();

        try {
            long adminId = authService.registerFirstAdmin(
                    "admin",
                    "admin@bank.com",
                    password,
                    confirmPassword
            );

            System.out.println("SUCCESS: First administrator created.");
            System.out.println("Administrator ID: " + adminId);

        } finally {
            java.util.Arrays.fill(password, '\0');
            java.util.Arrays.fill(confirmPassword, '\0');
        }
    }
}
