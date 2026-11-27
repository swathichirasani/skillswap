
package com.skillswap;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.sql.*;
import java.util.List;
import java.util.Objects;

@WebServlet("/api/*")
public class ApiServlet extends HttpServlet {

    // Send JSON response
    private void send(HttpServletResponse res, int status,
                      JSONObject data) throws IOException {

        res.setStatus(status);
        res.setContentType("application/json;charset=UTF-8");
        res.getWriter().write(data.toString());
    }

    // Read JSON request body
    private JSONObject body(HttpServletRequest req) throws IOException {

        StringBuilder content = new StringBuilder();

        try (var reader = req.getReader()) {
            String line;

            while ((line = reader.readLine()) != null) {
                content.append(line);
            }
        }

        return content.length() == 0
                ? new JSONObject()
                : new JSONObject(content.toString());
    }

    // Get logged-in user ID from session
    private int userId(HttpServletRequest req) {

        HttpSession session = req.getSession(false);

        return session == null || session.getAttribute("userId") == null
                ? 0
                : (int) session.getAttribute("userId");
    }

    // Check whether the user is logged in
    private boolean requireLogin(HttpServletRequest req,
                                 HttpServletResponse res)
            throws IOException {

        if (userId(req) == 0) {
            send(res, 401,
                    new JSONObject().put("error", "Please log in first."));
            return false;
        }

        return true;
    }

    // ================= GET REQUESTS =================

    @Override
    protected void doGet(HttpServletRequest req,
                         HttpServletResponse res) throws IOException {

        String path = req.getPathInfo() == null
                ? "/" : req.getPathInfo();

        try {

            switch (path) {

                // Get current logged-in user
                case "/me" -> {

                    int uid = userId(req);

                    if (uid == 0) {
                        send(res, 200,
                                new JSONObject().put("loggedIn", false));
                        return;
                    }

                    try (Connection con = DB.getConnection();
                         PreparedStatement ps = con.prepareStatement(
                                 "SELECT id, name, email, department, " +
                                         "year_of_study FROM users WHERE id=?")) {

                        ps.setInt(1, uid);

                        try (ResultSet rs = ps.executeQuery()) {

                            if (rs.next()) {

                                JSONObject user = new JSONObject()
                                        .put("id", rs.getInt("id"))
                                        .put("name", rs.getString("name"))
                                        .put("email", rs.getString("email"))
                                        .put("department", rs.getString("department"))
                                        .put("year", rs.getString("year_of_study"));

                                send(res, 200,
                                        new JSONObject()
                                                .put("loggedIn", true)
                                                .put("user", user));

                            } else {
                                send(res, 200,
                                        new JSONObject().put("loggedIn", false));
                            }
                        }
                    }
                }

                // Get skills of logged-in user
                case "/skills" -> {

                    if (!requireLogin(req, res)) return;

                    JSONArray skills = new JSONArray();

                    String sql =
                            "SELECT us.id, us.skill_type, s.id AS skill_id, " +
                                    "s.name, s.category " +
                                    "FROM user_skills us " +
                                    "JOIN skills s ON s.id = us.skill_id " +
                                    "WHERE us.user_id=? ORDER BY s.name";

                    try (Connection con = DB.getConnection();
                         PreparedStatement ps = con.prepareStatement(sql)) {

                        ps.setInt(1, userId(req));

                        try (ResultSet rs = ps.executeQuery()) {

                            while (rs.next()) {

                                skills.put(new JSONObject()
                                        .put("id", rs.getInt("id"))
                                        .put("skillId", rs.getInt("skill_id"))
                                        .put("name", rs.getString("name"))
                                        .put("category", rs.getString("category"))
                                        .put("type", rs.getString("skill_type")));
                            }
                        }
                    }

                    send(res, 200,
                            new JSONObject().put("skills", skills));
                }

                // Discover other students
                case "/discover" -> {

                    if (!requireLogin(req, res)) return;

                    String query = req.getParameter("q");

                    if (query == null) query = "";

                    JSONArray results = new JSONArray();

                    String sql =
                            "SELECT u.id, u.name, u.department, " +
                                    "u.year_of_study, s.name AS skill, s.category, " +
                                    "us.skill_type " +
                                    "FROM users u " +
                                    "JOIN user_skills us ON us.user_id=u.id " +
                                    "JOIN skills s ON s.id=us.skill_id " +
                                    "WHERE u.id<>? AND (s.name LIKE ? OR s.category LIKE ?) " +
                                    "ORDER BY u.name LIMIT 100";

                    try (Connection con = DB.getConnection();
                         PreparedStatement ps = con.prepareStatement(sql)) {

                        ps.setInt(1, userId(req));
                        ps.setString(2, "%" + query + "%");
                        ps.setString(3, "%" + query + "%");

                        try (ResultSet rs = ps.executeQuery()) {

                            while (rs.next()) {

                                results.put(new JSONObject()
                                        .put("userId", rs.getInt("id"))
                                        .put("name", rs.getString("name"))
                                        .put("department", rs.getString("department"))
                                        .put("year", rs.getString("year_of_study"))
                                        .put("skill", rs.getString("skill"))
                                        .put("category", rs.getString("category"))
                                        .put("type", rs.getString("skill_type")));
                            }
                        }
                    }

                    send(res, 200,
                            new JSONObject().put("results", results));
                }

                // Find matching students
                case "/matches" -> {

                    if (!requireLogin(req, res)) return;

                    JSONArray matches = new JSONArray();

                    String sql =
                            "SELECT DISTINCT u.id, u.name, u.department, " +
                                    "u.year_of_study, teach.name AS teaches, " +
                                    "learn.name AS wants " +
                                    "FROM users u " +
                                    "JOIN user_skills teach_us ON " +
                                    "teach_us.user_id=u.id AND teach_us.skill_type='TEACH' " +
                                    "JOIN skills teach ON teach.id=teach_us.skill_id " +
                                    "JOIN user_skills my_want ON " +
                                    "my_want.user_id=? AND my_want.skill_type='LEARN' " +
                                    "AND my_want.skill_id=teach.id " +
                                    "LEFT JOIN user_skills learn_us ON " +
                                    "learn_us.user_id=u.id AND learn_us.skill_type='LEARN' " +
                                    "LEFT JOIN skills learn ON learn.id=learn_us.skill_id " +
                                    "WHERE u.id<>? ORDER BY u.name";

                    try (Connection con = DB.getConnection();
                         PreparedStatement ps = con.prepareStatement(sql)) {

                        ps.setInt(1, userId(req));
                        ps.setInt(2, userId(req));

                        try (ResultSet rs = ps.executeQuery()) {

                            while (rs.next()) {

                                matches.put(new JSONObject()
                                        .put("userId", rs.getInt("id"))
                                        .put("name", rs.getString("name"))
                                        .put("department", rs.getString("department"))
                                        .put("year", rs.getString("year_of_study"))
                                        .put("teaches", rs.getString("teaches"))
                                        .put("wants", Objects.toString(
                                                rs.getString("wants"), "")));
                            }
                        }
                    }

                    send(res, 200,
                            new JSONObject().put("matches", matches));
                }

                // Get sent and received exchange requests
                case "/requests" -> {

                    if (!requireLogin(req, res)) return;

                    JSONArray requests = new JSONArray();

                    String sql =
                            "SELECT r.id, r.sender_id, r.receiver_id, " +
                                    "r.message, r.status, r.created_at, " +
                                    "u.name AS sender_name, v.name AS receiver_name " +
                                    "FROM exchange_requests r " +
                                    "JOIN users u ON u.id=r.sender_id " +
                                    "JOIN users v ON v.id=r.receiver_id " +
                                    "WHERE r.sender_id=? OR r.receiver_id=? " +
                                    "ORDER BY r.created_at DESC";

                    try (Connection con = DB.getConnection();
                         PreparedStatement ps = con.prepareStatement(sql)) {

                        ps.setInt(1, userId(req));
                        ps.setInt(2, userId(req));

                        try (ResultSet rs = ps.executeQuery()) {

                            while (rs.next()) {

                                requests.put(new JSONObject()
                                        .put("id", rs.getInt("id"))
                                        .put("senderId", rs.getInt("sender_id"))
                                        .put("receiverId", rs.getInt("receiver_id"))
                                        .put("sender", rs.getString("sender_name"))
                                        .put("receiver", rs.getString("receiver_name"))
                                        .put("message", rs.getString("message"))
                                        .put("status", rs.getString("status"))
                                        .put("createdAt",
                                                rs.getTimestamp("created_at").toString()));
                            }
                        }
                    }

                    send(res, 200,
                            new JSONObject().put("requests", requests));
                }

                default -> send(res, 404,
                        new JSONObject().put("error", "API endpoint not found."));
            }

        } catch (Exception e) {

            e.printStackTrace();

            send(res, 500,
                    new JSONObject().put("error",
                            "Server error. Check the Tomcat console and database settings."));
        }
    }

    // ================= POST REQUESTS =================

    @Override
    protected void doPost(HttpServletRequest req,
                          HttpServletResponse res) throws IOException {

        String path = req.getPathInfo() == null
                ? "/" : req.getPathInfo();

        try {

            JSONObject data = body(req);

            switch (path) {

                // Logout
                case "/logout" -> {

                    HttpSession session = req.getSession(false);

                    if (session != null) {
                        session.invalidate();
                    }

                    send(res, 200,
                            new JSONObject().put("message", "Logged out."));
                }

                // Register new student
                case "/register" -> {

                    String name = data.optString("name").trim();
                    String email = data.optString("email")
                            .trim().toLowerCase();
                    String password = data.optString("password");
                    String department = data.optString("department").trim();
                    String year = data.optString("year").trim();

                    if (name.isEmpty() || email.isEmpty()
                            || password.length() < 8) {

                        send(res, 400,
                                new JSONObject().put("error",
                                        "Enter your name, email and a password of at least 8 characters."));
                        return;
                    }

                    String sql =
                            "INSERT INTO users(name,email,password_hash," +
                                    "department,year_of_study) VALUES(?,?,?,?,?)";

                    try (Connection con = DB.getConnection();
                         PreparedStatement ps = con.prepareStatement(
                                 sql, Statement.RETURN_GENERATED_KEYS)) {

                        ps.setString(1, name);
                        ps.setString(2, email);
                        ps.setString(3, PasswordUtil.hashPassword(password));
                        ps.setString(4, department);
                        ps.setString(5, year);

                        ps.executeUpdate();

                        try (ResultSet keys = ps.getGeneratedKeys()) {

                            if (keys.next()) {

                                req.getSession(true)
                                        .setAttribute("userId", keys.getInt(1));
                            }
                        }
                    }

                    send(res, 201,
                            new JSONObject().put("message",
                                    "Account created successfully."));
                }

                // Login
                case "/login" -> {

                    String email = data.optString("email")
                            .trim().toLowerCase();

                    String password = data.optString("password");

                    String sql =
                            "SELECT id, password_hash FROM users WHERE email=?";

                    try (Connection con = DB.getConnection();
                         PreparedStatement ps = con.prepareStatement(sql)) {

                        ps.setString(1, email);

                        try (ResultSet rs = ps.executeQuery()) {

                            if (!rs.next() ||
                                    !PasswordUtil.verifyPassword(
                                            password,
                                            rs.getString("password_hash"))) {

                                send(res, 401,
                                        new JSONObject().put("error",
                                                "Invalid email or password."));
                                return;
                            }

                            HttpSession oldSession = req.getSession(false);

                            if (oldSession != null) {
                                oldSession.invalidate();
                            }

                            req.getSession(true)
                                    .setAttribute("userId", rs.getInt("id"));
                        }
                    }

                    send(res, 200,
                            new JSONObject().put("message", "Welcome back!"));
                }

                // Add or update a skill
                case "/skills" -> {

                    if (!requireLogin(req, res)) return;

                    String name = data.optString("name").trim();
                    String category = data.optString("category", "General").trim();
                    String type = data.optString("type");

                    if (name.isEmpty() ||
                            !(type.equals("TEACH") || type.equals("LEARN"))) {

                        send(res, 400,
                                new JSONObject().put("error",
                                        "Enter a skill and choose Teach or Learn."));
                        return;
                    }

                    try (Connection con = DB.getConnection()) {

                        int skillId;

                        String insertSkill =
                                "INSERT INTO skills(name,category) VALUES(?,?) " +
                                        "ON DUPLICATE KEY UPDATE id=LAST_INSERT_ID(id)";

                        try (PreparedStatement ps =
                                     con.prepareStatement(
                                             insertSkill,
                                             Statement.RETURN_GENERATED_KEYS)) {

                            ps.setString(1, name);
                            ps.setString(2, category);
                            ps.executeUpdate();

                            try (ResultSet keys = ps.getGeneratedKeys()) {
                                if (!keys.next()) {
                                    throw new SQLException("Could not retrieve skill ID.");
                                }
                                skillId = keys.getInt(1);
                            }
                        }

                        String insertUserSkill =
                                "INSERT INTO user_skills(user_id,skill_id,skill_type) " +
                                        "VALUES(?,?,?) " +
                                        "ON DUPLICATE KEY UPDATE skill_type=VALUES(skill_type)";

                        try (PreparedStatement ps =
                                     con.prepareStatement(insertUserSkill)) {

                            ps.setInt(1, userId(req));
                            ps.setInt(2, skillId);
                            ps.setString(3, type);
                            ps.executeUpdate();
                        }
                    }

                    send(res, 201,
                            new JSONObject().put("message", "Skill saved."));
                }

                // Send an exchange request
                case "/requests" -> {

                    if (!requireLogin(req, res)) return;

                    int receiver = data.optInt("receiverId");

                    String message = data.optString(
                            "message",
                            "I'd like to exchange skills with you."
                    );

                    if (receiver == 0 || receiver == userId(req)) {

                        send(res, 400,
                                new JSONObject().put("error",
                                        "Choose another student."));
                        return;
                    }

                    String sql =
                            "INSERT INTO exchange_requests" +
                                    "(sender_id,receiver_id,message) VALUES(?,?,?)";

                    try (Connection con = DB.getConnection();
                         PreparedStatement ps = con.prepareStatement(sql)) {

                        ps.setInt(1, userId(req));
                        ps.setInt(2, receiver);
                        ps.setString(3, message);

                        ps.executeUpdate();
                    }

                    send(res, 201,
                            new JSONObject().put("message",
                                    "Exchange request sent."));
                }

                default -> send(res, 404,
                        new JSONObject().put("error", "API endpoint not found."));
            }

        } catch (SQLIntegrityConstraintViolationException e) {

            send(res, 409,
                    new JSONObject().put("error",
                            "This email or skill entry already exists."));

        } catch (Exception e) {

            e.printStackTrace();

            send(res, 500,
                    new JSONObject().put("error",
                            "Server error. Check database settings."));
        }
    }

    // ================= PUT REQUESTS =================

    @Override
    protected void doPut(HttpServletRequest req,
                         HttpServletResponse res) throws IOException {

        if (!requireLogin(req, res)) return;

        try {

            JSONObject data = body(req);

            int id = data.optInt("id");
            String status = data.optString("status");

            if (!List.of("ACCEPTED", "REJECTED", "COMPLETED")
                    .contains(status)) {

                send(res, 400,
                        new JSONObject().put("error", "Invalid request status."));
                return;
            }

            String sql =
                    "UPDATE exchange_requests SET status=? " +
                            "WHERE id=? AND receiver_id=?";

            try (Connection con = DB.getConnection();
                 PreparedStatement ps = con.prepareStatement(sql)) {

                ps.setString(1, status);
                ps.setInt(2, id);
                ps.setInt(3, userId(req));

                int updated = ps.executeUpdate();

                if (updated == 0) {

                    send(res, 404,
                            new JSONObject().put("error",
                                    "Request not found or you cannot update it."));
                    return;
                }
            }

            send(res, 200,
                    new JSONObject().put("message", "Request updated."));

        } catch (Exception e) {

            e.printStackTrace();

            send(res, 500,
                    new JSONObject().put("error",
                            "Could not update request."));
        }
    }

    // ================= DELETE REQUESTS =================

    @Override
    protected void doDelete(HttpServletRequest req,
                            HttpServletResponse res) throws IOException {

        if (!requireLogin(req, res)) return;

        try {

            int id = Integer.parseInt(req.getParameter("id"));

            String sql =
                    "DELETE FROM user_skills WHERE id=? AND user_id=?";

            try (Connection con = DB.getConnection();
                 PreparedStatement ps = con.prepareStatement(sql)) {

                ps.setInt(1, id);
                ps.setInt(2, userId(req));

                ps.executeUpdate();
            }

            send(res, 200,
                    new JSONObject().put("message", "Skill removed."));

        } catch (Exception e) {

            e.printStackTrace();

            send(res, 500,
                    new JSONObject().put("error", "Could not remove skill."));
        }
    }
}
