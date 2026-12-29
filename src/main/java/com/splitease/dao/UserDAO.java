package com.splitease.dao;

import com.splitease.model.User;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** CRUD for table "users". Every query uses PreparedStatement (no SQL injection). */
public class UserDAO {

    private static volatile boolean upiColumnSeen;

    public List<User> findAll() {
        List<User> list = new ArrayList<>();
        try (Connection con = DBUtil.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT " + columns(con) + " FROM users u ORDER BY u.name");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(map(rs));
            }
        } catch (SQLException e) {
            throw DBUtil.wrap(e);
        }
        return list;
    }

    public User findById(int id) {
        try (Connection con = DBUtil.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "SELECT " + columns(con) + " FROM users u WHERE u.user_id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        } catch (SQLException e) {
            throw DBUtil.wrap(e);
        }
    }

    public boolean emailExists(String email) {
        String sql = "SELECT 1 FROM users WHERE LOWER(email) = LOWER(?)";
        try (Connection con = DBUtil.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw DBUtil.wrap(e);
        }
    }

    public User insert(User u) {
        String sql = "INSERT INTO users (name, email, phone) VALUES (?, ?, ?)";
        try (Connection con = DBUtil.getConnection();
             PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, u.getName());
            ps.setString(2, u.getEmail());
            ps.setString(3, u.getPhone());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    u.setId(keys.getInt(1));
                }
            }
            return u;
        } catch (SQLException e) {
            throw DBUtil.wrap(e);
        }
    }

    /** Sets or clears (null) the UPI ID. Returns false if the database has no upi_id column yet. */
    public boolean updateUpiId(int userId, String upiId) {
        try (Connection con = DBUtil.getConnection()) {
            if (!hasUpiColumn(con)) {
                return false;
            }
            try (PreparedStatement ps = con.prepareStatement("UPDATE users SET upi_id = ? WHERE user_id = ?")) {
                ps.setString(1, upiId);
                ps.setInt(2, userId);
                ps.executeUpdate();
            }
            return true;
        } catch (SQLException e) {
            throw DBUtil.wrap(e);
        }
    }

    /** Columns for map(), for a query where users has the alias u. */
    static String columns(Connection con) throws SQLException {
        return "u.user_id, u.name, u.email, u.phone, " + (hasUpiColumn(con) ? "u.upi_id" : "NULL") + " AS upi_id";
    }

    /** A database made before upgrade_v2.sql keeps working; it just has no UPI IDs. */
    private static boolean hasUpiColumn(Connection con) throws SQLException {
        if (!upiColumnSeen) {
            try (ResultSet rs = con.getMetaData().getColumns(con.getCatalog(), null, "users", "upi_id")) {
                upiColumnSeen = rs.next();
            }
        }
        return upiColumnSeen;
    }

    static User map(ResultSet rs) throws SQLException {
        return new User(rs.getInt("user_id"), rs.getString("name"), rs.getString("email"),
                rs.getString("phone"), rs.getString("upi_id"));
    }
}
