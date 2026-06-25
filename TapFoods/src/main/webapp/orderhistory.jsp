<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="java.sql.*, java.util.*" %>
<%
    // Database connection details
    String dbURL = "jdbc:mysql://localhost:3306/tapfoods";
    String dbUser = "root";
    String dbPassword = "Siripr@su9";

    // Assume userId is fetched from session
    Integer userId = (Integer) session.getAttribute("userId");

    if (userId == null) {
        response.sendRedirect("login.jsp"); // Redirect if user not logged in
        return;
    }

    List<Map<String, String>> orderDetails = new ArrayList<>();

    // Database query and result fetching
    try (Connection conn = DriverManager.getConnection(dbURL, dbUser, dbPassword)) {
        String query = "SELECT oi.subtotal, o.order_time, m.menu_name, r.restaurant_name " +
                       "FROM orderitem oi " +
                       "JOIN ordertable o ON oi.orderid = o.orderid " +
                       "JOIN menu m ON oi.menuid = m.menuid " +
                       "JOIN restaurant r ON o.restaurantid = r.restaurantid " +
                       "WHERE o.userid = ?";
        try (PreparedStatement stmt = conn.prepareStatement(query)) {
            stmt.setInt(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Map<String, String> order = new HashMap<>();
                    order.put("itemName", rs.getString("menu_name"));
                    order.put("restaurantName", rs.getString("restaurant_name"));
                    order.put("orderDate", rs.getString("order_time").split(" ")[0]);
                    order.put("orderTime", rs.getString("order_time").split(" ")[1]);
                    order.put("subtotal", String.format("%.2f", rs.getFloat("subtotal")));
                    orderDetails.add(order);
                }
            }
        }
    } catch (SQLException e) {
        e.printStackTrace();
    }
%>
<!DOCTYPE html>
<html>
<head>
    <meta charset="UTF-8">
    <title>Order History</title>
    <link rel="stylesheet" href="styles.css"> <!-- Link to external CSS -->
    <style>
        body {
            font-family: Arial, sans-serif;
            background-color: #f4f4f9;
            margin: 0;
            padding: 0;
        }
        .container {
            width: 80%;
            margin: 20px auto;
            background: #ffffff;
            padding: 20px;
            border-radius: 8px;
            box-shadow: 0 4px 8px rgba(0, 0, 0, 0.2);
        }
        h1 {
            text-align: center;
            color: #333;
        }
        table {
            width: 100%;
            border-collapse: collapse;
            margin: 20px 0;
        }
        table th, table td {
            padding: 12px;
            text-align: left;
            border-bottom: 1px solid #ddd;
        }
        table th {
            background-color: #007bff;
            color: white;
        }
        .no-orders {
            text-align: center;
            font-size: 1.2em;
            color: #888;
        }
    </style>
</head>
<body>
    <div class="container">
        <h1>Your Order History</h1>
        <%
            if (orderDetails.isEmpty()) {
        %>
            <p class="no-orders">No orders found. Start ordering now!</p>
        <%
            } else {
        %>
            <table>
                <thead>
                    <tr>
                        <th>Item Name</th>
                        <th>Restaurant Name</th>
                        <th>Order Date</th>
                        <th>Order Time</th>
                        <th>Amount</th>
                    </tr>
                </thead>
                <tbody>
                    <%
                        for (Map<String, String> order : orderDetails) {
                    %>
                    <tr>
                        <td><%= order.get("itemName") %></td>
                        <td><%= order.get("restaurantName") %></td>
                        <td><%= order.get("orderDate") %></td>
                        <td><%= order.get("orderTime") %></td>
                        <td><%= order.get("subtotal") %></td>
                    </tr>
                    <%
                        }
                    %>
                </tbody>
            </table>
        <%
            }
        %>
    </div>
</body>
</html>
