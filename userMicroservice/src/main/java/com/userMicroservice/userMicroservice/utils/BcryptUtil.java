package com.userMicroservice.userMicroservice.utils;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class BcryptUtil {

    private final static BCryptPasswordEncoder bCryptPasswordEncoder = new BCryptPasswordEncoder();

    public static String hashPassword(String Password){
        return bCryptPasswordEncoder.encode(Password);
    }

    public static boolean verify(String Password, String Hash){
        return bCryptPasswordEncoder.matches(Password, Hash);
    }

}
