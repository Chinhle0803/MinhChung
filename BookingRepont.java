package Persistency;

import connect.neo4j;
import entity.Bill;
import entity.Customer;
import entity.Room;
import entity.Booking;
import org.neo4j.driver.Session;

import java.util.List;

public class BookingRepont {
    private neo4j connect;

    public BookingRepont(neo4j connect) { this.connect = connect; }

    // a) Thêm khách hàng - Trả về true nếu tạo được node
    public boolean addCustomer(Customer c) {
        try(Session session = connect.openSession()){
            String query = "CREATE (c:Customer{id: $id, customerName: $n, phoneNumber: $p, email:$e}) RETURN c";
            return session.run(query, org.neo4j.driver.Values.parameters(
                    "id", c.getId(), "n", c.getCustomerName(), "p", c.getPhoneNumber(), "e", c.getEmail()
            )).hasNext();
        }
    }

    // b) Cập nhật phòng - Dùng SET r += {map} để viết cực ngắn
    public void updateRoom(Room r) {
        try(Session session = connect.openSession()){
            String query = "MATCH (r:Room{id: $id}) SET r+= {description: $d, type: $t, price: $p}";
            session.run(query, org.neo4j.driver.Values.parameters(
                    "id", r.getId(), "d", r.getDescription(), "t", r.getType(), "p", r.getPrice()
            ));
        }
    }

    public void updateCustomer(Customer c) {
        try(Session session = connect.openSession()){
            String query = "MATCH (c:Customer{id: $id}) SET c+= {customerName: $n, phoneNumber: $p, email:$e}";
            session.run(query, org.neo4j.driver.Values.parameters(
                    "id", c.getId(), "n", c.getCustomerName(), "p", c.getPhoneNumber(), "e", c.getEmail()
            ));
        };
    }


    public void updateBill(Bill b) {
        try (Session session = connect.openSession()) {
            String query = "MATCH (bill:Bill {id: $id}) " +
                    "SET bill.days = $d " +
                    "WITH bill " +
                    "MATCH (book:Booking {id: $bid}) " +
                    "MERGE (bill)-[:HAS_BOOKING]->(book)";

            session.run(query, org.neo4j.driver.Values.parameters(
                    "id", b.getId(),
                    "d", b.getDays(),
                    "bid", b.getBooking().getId()
            ));
        }
    }

CON
    // c) Liệt kê Booking - Dùng .list() để chuyển thẳng kết quả sang List
    public List<Booking> listBookings(int month, int year) {
        String my = String.format("/%02d/%d", month, year);
        try (Session session = connect.openSession()) {
            return session.run("MATCH (b:Booking) WHERE b.startDate ENDS WITH $my RETURN b",
                            org.neo4j.driver.Values.parameters("my", my))
                    .list(rec -> {
                        var n = rec.get("b").asNode();
                        return new Booking(n.get("id").asString(), n.get("startDate").asString(),
                                n.get("endDate").asString(), n.get("deposit").asString(), n.get("note").asString());
                    });
        }
    }

    // d) Tìm kiếm phòng
    public List<Room> listRooms(String key) {
        try (Session session = connect.openSession()) {
            String query = "MATCH (r:Room) WHERE any(p IN [r.description, r.type] WHERE toLower(p) CONTAINS toLower($k)) RETURN r";
            return session.run(query, org.neo4j.driver.Values.parameters("k", key))
                    .list(rec -> {
                        var n = rec.get("r").asNode();
                        return new Room(n.get("id").asString(), n.get("description").asString(), n.get("type").asString(),
                                n.get("bedOptions").asString(), n.get("sleepCount").asInt(),
                                n.get("smokingAllowed").asBoolean(), n.get("price").asString());
                    });
        }
    }

    // e) Lấy khách hàng theo ID
    public Customer getCustomerById(String id) {
        try (Session session = connect.openSession()) {
            var rec = session.run("MATCH (c:Customer {id:$id}) RETURN c",
                    org.neo4j.driver.Values.parameters("id", id)).single();
            if (rec != null) {
                var n = rec.get("c").asNode();
                return new Customer(n.get("id").asString(), n.get("customerName").asString(),
                        n.get("phoneNumber").asString(), n.get("email").asString());
            }
        } catch (Exception e) {
            return null;
        }
        return null;
    }

    // f) Xóa khách hàng - Dùng DETACH DELETE để xóa cả quan hệ nếu có
    public boolean deleteCustomer(String id) {
        try (Session session = connect.openSession()) {
            return session.run("MATCH (c:Customer {id:$id}) DETACH DELETE c RETURN count(c) > 0 as res",
                    org.neo4j.driver.Values.parameters("id", id)).next().get("res").asBoolean();
        }
    }
}
