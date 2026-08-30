import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

public class RmiServer {

        public static void main(String[] args) {
                try {
                        Registry registry = LocateRegistry.createRegistry(1099);
                        HotelService service = new HotelServiceImpl();
                        registry.rebind("HotelService", service);

                        System.out.println("=================================");
                        System.out.println(" HOTEL RMI SERVER RUNNING");
                        System.out.println(" RMI Port: 1099");
                        System.out.println(" Service Bound: HotelService");
                        System.out.println("=================================");
                } catch (Exception e) {
                        System.err.println("RMI Server Error:");
                        e.printStackTrace();
                }
        }
}
