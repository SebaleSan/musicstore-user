package com.duoc.user.dto;

public final class PasswordFormat {
    public static final String REGEXP = "^(?=.*[A-ZÑ])(?=.*[a-zñ])(?=.*\\d)(?=.*[^A-Za-zÑñ0-9\\s])\\S{8,100}$";
    public static final String MESSAGE = "La contraseña debe tener entre 8 y 100 caracteres, sin espacios, "
            + "con al menos una mayúscula, una minúscula, un número y un carácter especial";

    private PasswordFormat() {
    }
}
