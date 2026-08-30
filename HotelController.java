import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.rmi.Naming;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class HotelController {

    private static HotelService hotelService;

    // Admin Credentials
    private static final String ADMIN_USER = "admin";
    private static final String ADMIN_PASS = "admin123";
    private static boolean isAdminLoggedIn = false;

    public static void main(String[] args) {
        try {
            hotelService = (HotelService) Naming.lookup("rmi://localhost:1099/HotelService");

            HttpServer server = HttpServer.create(new InetSocketAddress(9980), 0);

            // Public Web Routes
            server.createContext("/", HotelController::handleCustomerHome);
            server.createContext("/reserve", HotelController::handleReserve);

            // Admin Routes
            server.createContext("/admin", HotelController::handleAdminPanel);
            server.createContext("/admin/login", HotelController::handleAdminLogin);
            server.createContext("/admin/logout", HotelController::handleAdminLogout);
            server.createContext("/cancel", HotelController::handleCancel);

            server.setExecutor(null);
            server.start();

            System.out.println("=================================");
            System.out.println(" C4K HOTEL CONTROLLER");
            System.out.println(" Guest Site:   http://localhost:9980/");
            System.out.println(" Admin Panel:  http://localhost:9980/admin");
            System.out.println("=================================");

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // Helper: Checks if a reservation matches search query (handles phone format
    // differences)
    private static boolean isReservationMatch(Reservation res, String searchQuery) {
        if (searchQuery.isEmpty())
            return false;

        String fullInfo = res.getCustomerName().toLowerCase(); // Format: "Name (Ph: +95... | email@...)"
        String resIdStr = String.valueOf(res.getId());

        // Exact match on Reservation ID
        if (resIdStr.equals(searchQuery)) {
            return true;
        }

        // Extract contact portion from "Name (Ph: ... | Email)" to ignore guest name
        int parenIndex = fullInfo.indexOf("(");
        if (parenIndex != -1) {
            String contactPortion = fullInfo.substring(parenIndex);

            // Check if query is found in contact portion (e.g., email or direct text)
            if (contactPortion.contains(searchQuery)) {
                return true;
            }

            // Phone normalization comparison (+95 9777826520 -> 09777826520)
            String digitsInContact = contactPortion.replaceAll("\\D+", ""); // Keep only numbers
            String digitsInQuery = searchQuery.replaceAll("\\D+", "");

            if (!digitsInQuery.isEmpty()) {
                // Strip country code 95 if present at start
                String normalizedContactDigits = digitsInContact.replaceFirst("^95", "0");
                String normalizedQueryDigits = digitsInQuery.replaceFirst("^95", "0");

                if (normalizedContactDigits.contains(normalizedQueryDigits)
                        || normalizedQueryDigits.contains(normalizedContactDigits)) {
                    return true;
                }
            }
        }
        return false;
    }

    // 1. PUBLIC GUEST PORTAL
    private static void handleCustomerHome(HttpExchange exchange) throws IOException {
        List<Room> rooms;
        List<Reservation> reservations;
        try {
            rooms = hotelService.getRooms();
            reservations = hotelService.getReservations();
        } catch (Exception e) {
            sendResponse(exchange, 500, "<h3>Error connecting to RMI Server. Please start RmiServer.java first.</h3>");
            return;
        }

        // Handle Guest Lookup Query Parameters
        String query = exchange.getRequestURI().getQuery();
        String searchQuery = "";
        if (query != null && query.contains("search=")) {
            searchQuery = URLDecoder.decode(query.split("search=")[1].split("&")[0], StandardCharsets.UTF_8).trim()
                    .toLowerCase();
        }

        // Filter reservations strictly by Phone, Email, or Reservation ID
        StringBuilder searchResultsHtml = new StringBuilder();
        if (!searchQuery.isEmpty()) {
            List<Reservation> matched = new ArrayList<>();
            for (Reservation res : reservations) {
                if (isReservationMatch(res, searchQuery)) {
                    matched.add(res);
                }
            }

            searchResultsHtml
                    .append("<div class='card-section' style='border: 2px solid #2563eb; background: #eff6ff;'>");
            searchResultsHtml.append("<h3 style='color:#1e40af; margin-bottom:15px;'>🔍 Search Results for: \"")
                    .append(searchQuery).append("\"</h3>");

            if (matched.isEmpty()) {
                searchResultsHtml.append(
                        "<p style='color:#64748b;'>No booking found matching that Phone Number, Email, or Reservation ID.</p>");
            } else {
                searchResultsHtml.append(
                        "<table><tr><th>Res ID</th><th>Guest Details</th><th>Room Booked</th><th>Check-In</th><th>Check-Out</th></tr>");
                for (Reservation r : matched) {
                    searchResultsHtml.append("""
                            <tr>
                                <td><b>#%d</b></td>
                                <td>%s</td>
                                <td><span class='badge badge-available'>Room %d</span></td>
                                <td>📅 %s</td>
                                <td>📅 %s</td>
                            </tr>
                            """.formatted(r.getId(), r.getCustomerName(), r.getRoomId(), r.getCheckIn(),
                            r.getCheckOut()));
                }
                searchResultsHtml.append("</table>");
            }
            searchResultsHtml.append("</div>");
        }

        StringBuilder roomGridHtml = new StringBuilder();
        for (Room r : rooms) {
            String badgeAndButton = r.isAvailable()
                    ? """
                            <div class='badge badge-available'>Available</div>
                            <button class='btn btn-primary' onclick="document.getElementById('roomIdSelect').value='%d'; document.getElementById('book').scrollIntoView({behavior: 'smooth'});">Select Room</button>
                            """
                            .formatted(r.getId())
                    : """
                            <div class='badge badge-reserved'>Reserved</div>
                            <button class='btn btn-disabled' disabled>Not Available</button>
                            """;

            roomGridHtml.append("""
                    <div class='room-card'>
                        <img src='%s' alt='Room Image' class='room-image'>
                        <div class='room-details'>
                            <span class='floor-badge'>Floor %d</span>
                            <div class='room-title'>Room %d</div>
                            <div class='room-type'>%s</div>
                            <div class='room-price'>Ks%,d <span>/ night</span></div>
                            %s
                        </div>
                    </div>
                    """.formatted(r.getImageUrl(), r.getFloor(), r.getId(), r.getType(), (int) r.getPrice(),
                    badgeAndButton));
        }

        StringBuilder selectOptionsHtml = new StringBuilder();
        for (Room r : rooms) {
            if (r.isAvailable()) {
                selectOptionsHtml.append("""
                        <option value='%d'>Room %d (Floor %d) - %s (Ks%,d)</option>
                        """.formatted(r.getId(), r.getId(), r.getFloor(), r.getType(), (int) r.getPrice()));
            }
        }

        String fullPageHtml = """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset='UTF-8'>
                    <title>C4K Hotel - Book Your Stay</title>
                    %s
                </head>
                <body>
                    <div class='navbar'>
                        <div class='navbar-brand'>🏨 C4K Hotel</div>
                        <ul class='navbar-menu'>
                            <li><a href='/'>Home</a></li>
                            <li><a href='#lookup'>Find My Booking</a></li>
                            <li><a href='#rooms'>Available Rooms</a></li>
                            <li><a href='#book'>Make Reservation</a></li>
                            <li><a href='/admin' style='color:#60a5fa;'>Staff Login</a></li>
                        </ul>
                    </div>

                    <div class='hero'>
                        <h1>Welcome to C4K Hotel</h1>
                        <p>Browse our 50 luxury rooms across 5 floors and manage your reservations.</p>
                    </div>

                    <div class='contact-floating'>
                        <h4>Contact Support</h4>
                        <ul>
                            <li><a href='tel:09999888000'>📞 09-999888000</a></li>
                            <li><a href='mailto:c4khotel@gmail.com'>✉️ c4khotel@gmail.com</a></li>
                        </ul>
                    </div>

                    <div class='container'>

                        <!-- SECURE BOOKING SEARCH SECTION -->
                        <div class='card-section' id='lookup'>
                            <h2 style='text-align:center; margin-bottom:10px;'>Find Your Reservation</h2>
                            <p style='text-align:center; color:#64748b; margin-bottom:20px;'>Enter your phone number, email address, or Reservation ID to look up your stay.</p>
                            <form action='/' method='GET' style='display:flex; gap:10px; max-width:600px; margin:0 auto;'>
                                <input type='text' name='search' placeholder='e.g., 09777826520 or 1002' required style='flex:1; padding:10px; border:1px solid #cbd5e1; border-radius:6px;'>
                                <button type='submit' class='btn btn-primary' style='width:auto; padding:10px 25px;'>Search</button>
                            </form>
                        </div>

                        <!-- SEARCH RESULTS PLACEHOLDER -->
                        %s

                        <h2 class='section-title' id='rooms'>Our 50 Rooms & Suites</h2>
                        <div class='room-grid'>
                            %s
                        </div>

                        <div class='card-section' id='book'>
                            <h2 style='text-align:center; margin-bottom:20px;'>Guest Reservation</h2>
                            <form action='/reserve' method='POST' class='inline-form'>
                                <div><label>Full Name</label><input type='text' name='customerName' required placeholder='e.g., John Doe'></div>
                                <div><label>Phone Number</label><input type='tel' name='phone' required placeholder='e.g., 09123456789'></div>
                                <div><label>Email Address</label><input type='email' name='email' required placeholder='e.g., john@example.com'></div>
                                <div>
                                    <label>Select Room</label>
                                    <select name='roomId' id='roomIdSelect'>
                                        %s
                                    </select>
                                </div>
                                <div><label>Check-In Date</label><input type='date' name='checkIn' required></div>
                                <div><label>Check-Out Date</label><input type='date' name='checkOut' required></div>
                                <button type='submit' class='btn btn-primary' style='margin-top:10px;'>Confirm Booking</button>
                            </form>
                        </div>
                    </div>
                </body>
                </html>
                """
                .formatted(getSharedStyles(), searchResultsHtml.toString(), roomGridHtml.toString(),
                        selectOptionsHtml.toString());

        sendResponse(exchange, 200, fullPageHtml);
    }

    // 2. ADMIN PANEL
    private static void handleAdminPanel(HttpExchange exchange) throws IOException {
        if (!isAdminLoggedIn) {
            renderAdminLoginForm(exchange, false);
            return;
        }

        List<Room> rooms;
        List<Reservation> reservations;
        try {
            rooms = hotelService.getRooms();
            reservations = hotelService.getReservations();
        } catch (Exception e) {
            sendResponse(exchange, 500, "<h3>Error connecting to RMI Server</h3>");
            return;
        }

        // Handle Admin Search Parameter
        String query = exchange.getRequestURI().getQuery();
        String adminSearch = "";
        if (query != null && query.contains("search=")) {
            adminSearch = URLDecoder.decode(query.split("search=")[1].split("&")[0], StandardCharsets.UTF_8).trim()
                    .toLowerCase();
        }

        // Filter active reservations for Admin
        List<Reservation> filteredReservations = new ArrayList<>();
        if (!adminSearch.isEmpty()) {
            for (Reservation res : reservations) {
                // Admin can search by Res ID, Phone, Email, OR Guest Name
                if (res.getCustomerName().toLowerCase().contains(adminSearch)
                        || String.valueOf(res.getId()).equals(adminSearch) || isReservationMatch(res, adminSearch)) {
                    filteredReservations.add(res);
                }
            }
        } else {
            filteredReservations = reservations;
        }

        StringBuilder reservationsTableHtml = new StringBuilder();
        if (filteredReservations.isEmpty()) {
            reservationsTableHtml
                    .append("<p style='color:#64748b; padding:20px 0;'>No matching reservations found.</p>");
        } else {
            reservationsTableHtml.append(
                    "<table><tr><th>Res ID</th><th>Guest Name & Contact</th><th>Room ID</th><th>Check-In</th><th>Check-Out</th><th>Action</th></tr>");
            for (Reservation res : filteredReservations) {
                reservationsTableHtml.append("""
                        <tr>
                            <td>#%d</td>
                            <td><b>%s</b></td>
                            <td>Room %d</td>
                            <td>%s</td>
                            <td>%s</td>
                            <td>
                                <form action='/cancel' method='POST' style='display:inline;'>
                                    <input type='hidden' name='reservationId' value='%d'>
                                    <button type='submit' class='btn-danger'>Check-Out / Cancel</button>
                                </form>
                            </td>
                        </tr>
                        """.formatted(res.getId(), res.getCustomerName(), res.getRoomId(), res.getCheckIn(),
                        res.getCheckOut(), res.getId()));
            }
            reservationsTableHtml.append("</table>");
        }

        StringBuilder roomStatusTableHtml = new StringBuilder();
        for (Room r : rooms) {
            String badgeHtml = r.isAvailable()
                    ? "<span class='badge badge-available'>Available</span>"
                    : "<span class='badge badge-reserved'>Occupied</span>";

            roomStatusTableHtml.append("""
                    <tr>
                        <td>Room %d</td>
                        <td>Floor %d</td>
                        <td>%s</td>
                        <td>Ks%,d</td>
                        <td>%s</td>
                    </tr>
                    """.formatted(r.getId(), r.getFloor(), r.getType(), (int) r.getPrice(), badgeHtml));
        }

        String fullAdminHtml = """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset='UTF-8'>
                    <title>C4K Hotel - Admin Dashboard</title>
                    %s
                </head>
                <body>
                    <div class='navbar' style='background: #0f172a;'>
                        <div class='navbar-brand'>⚙️ C4K Reception Dashboard</div>
                        <ul class='navbar-menu'>
                            <li><a href='/'>Public Site</a></li>
                            <li><a href='/admin/logout' style='color:#ef4444;'>Logout</a></li>
                        </ul>
                    </div>

                    <div class='container' style='margin-top:40px;'>
                        <div class='card-section'>
                            <div style='display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:15px; margin-bottom:15px;'>
                                <h2>Active Guest Bookings</h2>
                                <!-- ADMIN SEARCH BAR -->
                                <form action='/admin' method='GET' style='display:flex; gap:8px;'>
                                    <input type='text' name='search' value='%s' placeholder='Search by Name, Phone, Email, ID...' style='padding:8px 12px; border:1px solid #cbd5e1; border-radius:6px; width:260px;'>
                                    <button type='submit' class='btn btn-primary' style='width:auto; padding:8px 16px;'>Search</button>
                                    %s
                                </form>
                            </div>
                            %s
                        </div>

                        <div class='card-section'>
                            <h2>50-Room Inventory Status</h2>
                            <table>
                                <tr><th>Room ID</th><th>Floor</th><th>Type</th><th>Rate</th><th>Status</th></tr>
                                %s
                            </table>
                        </div>
                    </div>
                </body>
                </html>
                """
                .formatted(
                        getSharedStyles(),
                        adminSearch,
                        adminSearch.isEmpty() ? ""
                                : "<a href='/admin' class='btn' style='background:#e2e8f0; color:#475569; padding:8px 12px; text-decoration:none; border-radius:6px;'>Clear</a>",
                        reservationsTableHtml.toString(),
                        roomStatusTableHtml.toString());

        sendResponse(exchange, 200, fullAdminHtml);
    }

    private static void handleAdminLogin(HttpExchange exchange) throws IOException {
        if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            Map<String, String> params = parseFormData(exchange.getRequestBody());
            String user = params.get("username");
            String pass = params.get("password");

            if (ADMIN_USER.equals(user) && ADMIN_PASS.equals(pass)) {
                isAdminLoggedIn = true;
                redirect(exchange, "/admin");
                return;
            } else {
                renderAdminLoginForm(exchange, true);
                return;
            }
        }
        redirect(exchange, "/admin");
    }

    private static void handleAdminLogout(HttpExchange exchange) throws IOException {
        isAdminLoggedIn = false;
        redirect(exchange, "/");
    }

    private static void renderAdminLoginForm(HttpExchange exchange, boolean hasError) throws IOException {
        String errorMsgHtml = hasError
                ? "<p style='color:#ef4444; text-align:center; margin-bottom:15px; font-weight:600;'>Invalid Username or Password</p>"
                : "";
        String loginPageHtml = """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset='UTF-8'>
                    <title>Admin Login - C4K Hotel</title>
                    %s
                </head>
                <body>
                    <div class='navbar'>
                        <div class='navbar-brand'>🏨 C4K Hotel</div>
                        <ul class='navbar-menu'>
                            <li><a href='/'>Back to Home</a></li>
                        </ul>
                    </div>
                    <div class='container' style='margin-top:80px;'>
                        <div class='card-section' style='max-width:380px; margin:0 auto;'>
                            <h2 style='text-align:center; margin-bottom:20px;'>Staff Portal Login</h2>
                            %s
                            <form action='/admin/login' method='POST' class='inline-form'>
                                <div><label>Username</label><input type='text' name='username' required></div>
                                <div><label>Password</label><input type='password' name='password' required></div>
                                <button type='submit' class='btn btn-primary' style='margin-top:10px;'>Login</button>
                            </form>
                        </div>
                    </div>
                </body>
                </html>
                """.formatted(getSharedStyles(), errorMsgHtml);
        sendResponse(exchange, 200, loginPageHtml);
    }

    private static void handleReserve(HttpExchange exchange) throws IOException {
        if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            Map<String, String> params = parseFormData(exchange.getRequestBody());
            try {
                if (params.get("roomId") != null) {
                    String fullDetails = params.get("customerName") + " (Ph: " + params.get("phone") + " | "
                            + params.get("email") + ")";
                    hotelService.makeReservation(
                            fullDetails,
                            Integer.parseInt(params.get("roomId")),
                            params.get("checkIn"),
                            params.get("checkOut"));
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        redirect(exchange, "/");
    }

    private static void handleCancel(HttpExchange exchange) throws IOException {
        if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            Map<String, String> params = parseFormData(exchange.getRequestBody());
            try {
                if (params.get("reservationId") != null) {
                    hotelService.cancelReservation(Integer.parseInt(params.get("reservationId")));
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        redirect(exchange, "/admin");
    }

    private static String getSharedStyles() {
        return """
                <style>
                    * { box-sizing: border-box; margin: 0; padding: 0; font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif; }
                    body { background-color: #f8fafc; color: #1e293b; line-height: 1.5; }
                    .navbar { background: #1e293b; color: white; padding: 15px 40px; display: flex; justify-content: space-between; align-items: center; }
                    .navbar-brand { font-size: 20px; font-weight: bold; }
                    .navbar-menu { display: flex; list-style: none; gap: 20px; }
                    .navbar-menu a { color: #cbd5e1; text-decoration: none; font-weight: 500; }
                    .hero { background: linear-gradient(135deg, #1e3a8a, #3b82f6); color: white; text-align: center; padding: 40px 20px; }
                    .hero h1 { font-size: 32px; margin-bottom: 8px; }
                    .container { max-width: 1200px; margin: 30px auto; padding: 0 20px; }
                    .section-title { font-size: 24px; margin-bottom: 20px; text-align: center; }
                    .room-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(260px, 1fr)); gap: 20px; margin-bottom: 40px; }
                    .room-card { background: white; border-radius: 10px; overflow: hidden; box-shadow: 0 4px 6px -1px rgba(0,0,0,0.1); transition: transform 0.2s; }
                    .room-card:hover { transform: translateY(-3px); }
                    .room-image { width: 100%; height: 160px; object-fit: cover; }
                    .room-details { padding: 16px; position: relative; }
                    .floor-badge { background: #e2e8f0; color: #475569; font-size: 11px; font-weight: 700; padding: 2px 8px; border-radius: 12px; position: absolute; top: 16px; right: 16px; }
                    .room-title { font-size: 18px; font-weight: bold; margin-top: 4px; }
                    .room-type { color: #64748b; font-size: 14px; margin-bottom: 8px; }
                    .room-price { font-size: 18px; font-weight: bold; color: #2563eb; margin-bottom: 12px; }
                    .room-price span { font-size: 12px; color: #94a3b8; font-weight: normal; }
                    .badge { display: inline-block; padding: 4px 10px; border-radius: 6px; font-size: 12px; font-weight: 600; margin-bottom: 12px; }
                    .badge-available { background: #dcfce7; color: #15803d; }
                    .badge-reserved { background: #fee2e2; color: #b91c1c; }
                    .btn { width: 100%; padding: 10px; border: none; border-radius: 6px; font-weight: 600; cursor: pointer; transition: 0.2s; }
                    .btn-primary { background: #2563eb; color: white; }
                    .btn-primary:hover { background: #1d4ed8; }
                    .btn-disabled { background: #e2e8f0; color: #94a3b8; cursor: not-allowed; }
                    .btn-danger { background: #ef4444; color: white; border: none; padding: 6px 12px; border-radius: 4px; cursor: pointer; }
                    .card-section { background: white; border-radius: 10px; padding: 25px; box-shadow: 0 4px 6px -1px rgba(0,0,0,0.1); margin-bottom: 30px; }
                    .inline-form { display: grid; grid-template-columns: repeat(auto-fit, minmax(200px, 1fr)); gap: 15px; }
                    .inline-form label { font-size: 13px; font-weight: bold; color: #475569; display: block; margin-bottom: 5px; }
                    .inline-form input, .inline-form select { width: 100%; padding: 10px; border: 1px solid #cbd5e1; border-radius: 6px; font-size: 14px; }
                    .contact-floating { position: fixed; bottom: 20px; right: 20px; background: white; padding: 15px 20px; border-radius: 10px; box-shadow: 0 10px 15px -3px rgba(0,0,0,0.1); z-index: 100; border: 1px solid #e2e8f0; }
                    .contact-floating h4 { font-size: 14px; margin-bottom: 8px; color: #1e293b; }
                    .contact-floating ul { list-style: none; font-size: 13px; }
                    .contact-floating a { color: #2563eb; text-decoration: none; display: block; margin-bottom: 4px; }
                    table { width: 100%; border-collapse: collapse; margin-top: 15px; }
                    th, td { text-align: left; padding: 12px; border-bottom: 1px solid #e2e8f0; font-size: 14px; }
                    th { background: #f8fafc; color: #475569; font-weight: 600; }
                </style>
                """;
    }

    private static Map<String, String> parseFormData(InputStream is) throws IOException {
        Map<String, String> map = new HashMap<>();
        String body = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        for (String pair : body.split("&")) {
            String[] kv = pair.split("=");
            if (kv.length == 2) {
                map.put(URLDecoder.decode(kv[0], StandardCharsets.UTF_8),
                        URLDecoder.decode(kv[1], StandardCharsets.UTF_8));
            }
        }
        return map;
    }

    private static void sendResponse(HttpExchange exchange, int statusCode, String response) throws IOException {
        byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        OutputStream os = exchange.getResponseBody();
        os.write(bytes);
        os.close();
    }

    private static void redirect(HttpExchange exchange, String location) throws IOException {
        exchange.getResponseHeaders().set("Location", location);
        exchange.sendResponseHeaders(302, -1);
    }
}