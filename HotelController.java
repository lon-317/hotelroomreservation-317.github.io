import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.rmi.Naming;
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

            // Web Routes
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
            System.out.println("HOTEL Server Running...");

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // 1. PUBLIC GUEST PORTAL
    private static void handleCustomerHome(HttpExchange exchange) throws IOException {
        List<Room> rooms = hotelService.getRooms();

        // Build dynamic room grid HTML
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
                        <div class='room-icon'>🏨</div>
                        <div class='room-title'>Room %d</div>
                        <div class='room-type'>%s</div>
                        <div class='room-price'>Ks%d <span>/ night</span></div>
                        %s
                    </div>
                    """.formatted(r.getId(), r.getType(), (int) r.getPrice(), badgeAndButton));
        }

        // Build dynamic room select dropdown HTML
        StringBuilder selectOptionsHtml = new StringBuilder();
        for (Room r : rooms) {
            if (r.isAvailable()) {
                selectOptionsHtml.append("""
                        <option value='%d'>Room %d - %s</option>
                        """.formatted(r.getId(), r.getId(), r.getType()));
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
                            <li><a href='#rooms'>Available Rooms</a></li>
                            <li><a href='#book'>Make Reservation</a></li>
                            <li><a href='/admin' style='color:#60a5fa;'>Staff Login</a></li>
                        </ul>
                    </div>

                    <div class='hero'>
                        <h1>Welcome to C4K Hotel</h1>
                        <p>No account needed! Reserve your room directly below.</p>
                    </div>

                    <!-- FLOATING RIGHT CONTACT BOX -->
                    <div class='contact-floating'>
                        <h4>Contact Us</h4>
                        <ul>
                            <li><a href='tel:09999888000'>📞 09-999888000</a></li>
                            <li><a href='mailto:c4khotel@gmail.com'>✉️ c4khotel@gmail.com</a></li>
                        </ul>
                    </div>

                    <div class='container'>
                        <h2 class='section-title' id='rooms'>Available Rooms</h2>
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
                .formatted(getSharedStyles(), roomGridHtml.toString(), selectOptionsHtml.toString());

        sendResponse(exchange, 200, fullPageHtml);
    }

    // 2. ADMIN PANEL & LOGIN GATE
    private static void handleAdminPanel(HttpExchange exchange) throws IOException {
        if (!isAdminLoggedIn) {
            renderAdminLoginForm(exchange, false);
            return;
        }

        List<Room> rooms = hotelService.getRooms();
        List<Reservation> reservations = hotelService.getReservations();

        StringBuilder reservationsTableHtml = new StringBuilder();
        if (reservations.isEmpty()) {
            reservationsTableHtml.append(
                    "<p style='color:#64748b; padding:20px 0;'>No active reservations currently on record.</p>");
        } else {
            reservationsTableHtml.append(
                    "<table><tr><th>Res ID</th><th>Guest Name / Contact</th><th>Room ID</th><th>Check-In</th><th>Check-Out</th><th>Action</th></tr>");
            for (Reservation res : reservations) {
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
                                    <button type='submit' class='btn-danger'>Cancel / Check-Out</button>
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
                        <td>%s</td>
                        <td>Ks%d</td>
                        <td>%s</td>
                    </tr>
                    """.formatted(r.getId(), r.getType(), (int) r.getPrice(), badgeHtml));
        }

        String fullAdminHtml = """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset='UTF-8'>
                    <title>C4K Hotel - Reception Desk</title>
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
                            <h2>Active Reservations & Guest Contact Details</h2>
                            %s
                        </div>

                        <div class='card-section'>
                            <h2>Inventory Status</h2>
                            <table>
                                <tr><th>Room ID</th><th>Type</th><th>Rate</th><th>Current State</th></tr>
                                %s
                            </table>
                        </div>
                    </div>
                </body>
                </html>
                """.formatted(getSharedStyles(), reservationsTableHtml.toString(), roomStatusTableHtml.toString());

        sendResponse(exchange, 200, fullAdminHtml);
    }

    // 3. ADMIN AUTHENTICATION HANDLERS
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
                            <h2 style='text-align:center; margin-bottom:20px;'>Admin Portal Login</h2>
                            %s
                            <form action='/admin/login' method='POST' class='inline-form'>
                                <div><label>Username</label><input type='text' name='username' required></div>
                                <div><label>Password</label><input type='password' name='password' required></div>
                                <button type='submit' class='btn btn-primary' style='margin-top:10px;'>Login to Dashboard</button>
                            </form>
                        </div>
                    </div>
                </body>
                </html>
                """
                .formatted(getSharedStyles(), errorMsgHtml);

        sendResponse(exchange, 200, loginPageHtml);
    }

    // ACTION HANDLERS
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

    // SHARED CSS STYLES WITH FLOATING POSITIONING
    private static String getSharedStyles() {
        return """
                <style>
                    * { box-sizing: border-box; margin: 0; padding: 0; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; }
                    body { background: #f8fafc; color: #1e293b; padding-bottom: 50px; }
                    .navbar { background: linear-gradient(90deg, #0f172a, #1e3a8a); color: white; display: flex; justify-content: space-between; align-items: center; padding: 15px 40px; }
                    .navbar-brand { font-size: 20px; font-weight: 700; }
                    .navbar-menu { display: flex; gap: 20px; list-style: none; }
                    .navbar-menu a { color: #cbd5e1; text-decoration: none; font-size: 14px; font-weight: 500; }
                    .navbar-menu a:hover { color: white; }
                    .hero { text-align: center; margin: 40px 0 20px; }
                    .container { max-width: 1000px; margin: 0 auto; padding: 0 20px; }

                    /* FLOATING CONTACT CARD CSS */
                    .contact-floating {
                        position: fixed;
                        bottom: 25px;
                        right: 20px;
                        z-index: 1000;
                        background-color: #ffffff;
                        border-radius: 12px;
                        box-shadow: 0 10px 25px -5px rgba(0,0,0,0.15), 0 8px 10px -6px rgba(0,0,0,0.1);
                        border: 1px solid #e5e7eb;
                        padding: 18px 22px;
                        min-width: 260px;
                    }
                    .contact-floating h4 { color: #2563eb; font-size: 16px; font-weight: 700; margin-bottom: 10px; border-bottom: 2px solid #eff6ff; padding-bottom: 4px; }
                    .contact-floating ul { list-style: none; display: flex; flex-direction: column; gap: 8px; }
                    .contact-floating li a { color: #374151; text-decoration: none; font-weight: 500; font-size: 14px; transition: color 0.2s; }
                    .contact-floating li a:hover { color: #2563eb; }

                    .section-title { margin: 30px 0 15px; font-size: 22px; text-align: center; }
                    .room-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(280px, 1fr)); gap: 20px; margin-bottom: 40px; }
                    .room-card { background: white; border-radius: 12px; border: 1px solid #e2e8f0; padding: 20px; text-align: center; box-shadow: 0 2px 4px rgba(0,0,0,0.05); }
                    .room-icon { font-size: 36px; margin-bottom: 10px; }
                    .room-title { font-size: 18px; font-weight: 700; }
                    .room-type { color: #64748b; margin-bottom: 8px; }
                    .room-price { font-size: 20px; font-weight: 700; color: #2563eb; margin-bottom: 12px; }
                    .room-price span { font-size: 12px; color: #94a3b8; font-weight: 400; }
                    .badge { display: inline-block; padding: 4px 12px; border-radius: 999px; font-size: 12px; font-weight: 600; margin-bottom: 15px; }
                    .badge-available { background: #dcfce7; color: #166534; }
                    .badge-reserved { background: #fee2e2; color: #991b1b; }
                    .card-section { background: white; border-radius: 12px; border: 1px solid #e2e8f0; padding: 30px; margin-bottom: 30px; box-shadow: 0 2px 4px rgba(0,0,0,0.05); }
                    .inline-form { display: flex; flex-direction: column; gap: 15px; }
                    .inline-form div { display: flex; flex-direction: column; text-align: left; gap: 5px; }
                    .inline-form label { font-size: 14px; font-weight: 600; color: #475569; }
                    .inline-form input, .inline-form select { padding: 10px; border: 1px solid #cbd5e1; border-radius: 6px; font-size: 14px; }
                    .btn { display: inline-block; width: 100%; padding: 10px 16px; border-radius: 6px; border: none; font-weight: 600; cursor: pointer; text-align: center; transition: 0.2s; }
                    .btn-primary { background: #2563eb; color: white; }
                    .btn-primary:hover { background: #1d4ed8; }
                    .btn-disabled { background: #e2e8f0; color: #94a3b8; cursor: not-allowed; }
                    .btn-danger { background: #ef4444; color: white; border: none; padding: 6px 12px; border-radius: 4px; cursor: pointer; font-size: 12px; }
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
        exchange.close();
    }
}