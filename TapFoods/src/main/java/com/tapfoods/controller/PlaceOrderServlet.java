package com.tapfoods.controller;

import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Map;
import java.util.logging.Logger;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import com.tapfoods.models.Cart;
import com.tapfoods.models.CartItem;

@WebServlet("/placeOrder")
public class PlaceOrderServlet extends HttpServlet {

    private static final String DB_URL = "jdbc:mysql://localhost:3306/tapfoods";
    private static final String DB_USER = "root";
    private static final String DB_PASSWORD = "Siripr@su9";

    private static final Logger logger = Logger.getLogger(PlaceOrderServlet.class.getName());

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        HttpSession session = request.getSession();
        Cart cart = (Cart) session.getAttribute("cart");

        if (cart != null && !cart.getItems().isEmpty()) {
            float totalAmount;
            try {
                totalAmount = Float.parseFloat(request.getParameter("totalAmount"));
            } catch (NumberFormatException e) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Invalid total amount");
                return;
            }

            Connection conn = null;
            PreparedStatement orderStmt = null;
            PreparedStatement itemStmt = null;
            PreparedStatement historyStmt = null;
            PreparedStatement menuStmt = null;

            try {
                conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PASSWORD);
                conn.setAutoCommit(false); // Start transaction

                // Insert into ordertable with restaurantid
                String insertOrderTable = "INSERT INTO ordertable (userid, total_amount, restaurantid) VALUES (?, ?, ?)";
                orderStmt = conn.prepareStatement(insertOrderTable, PreparedStatement.RETURN_GENERATED_KEYS);

                Integer userId = (Integer) session.getAttribute("userId");
                if (userId == null) {
                    throw new SQLException("User ID is missing from session");
                }

                // Fetch restaurantid based on cart items
                int restaurantId = 0;
                for (Map.Entry<Integer, CartItem> entry : cart.getItems().entrySet()) {
                    CartItem item = entry.getValue();
                    if (restaurantId == 0) {
                        String selectMenuQuery = "SELECT restaurantid FROM menu WHERE menuid = ?";
                        menuStmt = conn.prepareStatement(selectMenuQuery);
                        menuStmt.setInt(1, item.getItemid());
                        var resultSet = menuStmt.executeQuery();
                        if (resultSet.next()) {
                            restaurantId = resultSet.getInt("restaurantid");
                        }
                        menuStmt.close();
                    }
                }

                orderStmt.setInt(1, userId);
                orderStmt.setFloat(2, totalAmount);
                orderStmt.setInt(3, restaurantId);
                orderStmt.executeUpdate();

                int orderId;
                try (var generatedKeys = orderStmt.getGeneratedKeys()) {
                    if (generatedKeys.next()) {
                        orderId = generatedKeys.getInt(1);
                    } else {
                        throw new SQLException("Failed to retrieve order ID");
                    }
                }

                // Insert into orderitem table
                String insertOrderItem = "INSERT INTO orderitem (orderid, menuid, quantity, subtotal) VALUES (?, ?, ?, ?)";
                itemStmt = conn.prepareStatement(insertOrderItem);
                for (Map.Entry<Integer, CartItem> entry : cart.getItems().entrySet()) {
                    CartItem item = entry.getValue();
                    itemStmt.setInt(1, orderId);
                    itemStmt.setInt(2, item.getItemid());
                    itemStmt.setInt(3, item.getQuantity());
                    itemStmt.setFloat(4, item.getSubtotal());
                    itemStmt.addBatch();
                }
                itemStmt.executeBatch();

                // Insert into orderhistory table
                String insertOrderHistory = "INSERT INTO orderhistory (userid, orderid, total_amount) VALUES (?, ?, ?)";
                historyStmt = conn.prepareStatement(insertOrderHistory);
                historyStmt.setInt(1, userId);
                historyStmt.setInt(2, orderId);
                historyStmt.setFloat(3, totalAmount);
                historyStmt.executeUpdate();

                // Commit transaction
                conn.commit();
                session.removeAttribute("cart"); // Clear the cart

                // Redirect to success page
                response.sendRedirect("orderSuccess.jsp");
            } catch (SQLException e) {
                if (conn != null) {
                    try {
                        conn.rollback(); // Rollback transaction on error
                    } catch (SQLException ex) {
                        e.addSuppressed(ex);
                    }
                }
                throw new ServletException("Database error during order placement", e);
            } finally {
                try { if (orderStmt != null) orderStmt.close(); } catch (SQLException ignored) {}
                try { if (itemStmt != null) itemStmt.close(); } catch (SQLException ignored) {}
                try { if (historyStmt != null) historyStmt.close(); } catch (SQLException ignored) {}
                try { if (menuStmt != null) menuStmt.close(); } catch (SQLException ignored) {}
                try { if (conn != null) conn.close(); } catch (SQLException ignored) {}
            }
        } else {
            response.sendRedirect("cart.jsp"); // Redirect to cart if it's empty
        }
    }
}
