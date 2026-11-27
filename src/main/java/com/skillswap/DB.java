package com.skillswap;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class DB {

    private static final String URL =
            "jdbc:mysql://localhost:3306/skillswap_db?useSSL=false&serverTimezone=Asia/Kolkata&allowPublicKeyRetrieval=true";

    private static final String USER = "root";
    private static final String PASSWORD = "admin";

    private DB() {}

    public static Connection getConnection() throws SQLException {

        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new SQLException("MySQL JDBC Driver not found!", e);
        }

        return DriverManager.getConnection(URL, USER, PASSWORD);
    }
}