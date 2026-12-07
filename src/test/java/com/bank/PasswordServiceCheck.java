
package com.bank;

import com.bank.service.PasswordService;

public class PasswordServiceCheck {

    public static void main(String[] args) {

        char[] password = "MyBank@123".toCharArray();

        String hash = PasswordService.hashPassword(password);

        System.out.println("Password hashed successfully.");

        System.out.println(
                "Correct password: "
                        + PasswordService.verifyPassword(password, hash)
        );

        char[] wrongPassword = "WrongPassword".toCharArray();

        System.out.println(
                "Wrong password: "
                        + PasswordService.verifyPassword(wrongPassword, hash)
        );

        System.out.println(
                "Different salt: "
                        + !hash.equals(PasswordService.hashPassword(password))
        );

        java.util.Arrays.fill(password, '\0');
        java.util.Arrays.fill(wrongPassword, '\0');
    }
}
