package com.gulfshore.pms.config.demo;

import com.gulfshore.pms.dto.request.CreateReservationRequest;
import com.gulfshore.pms.dto.request.EmployeeRequest;
import com.gulfshore.pms.dto.request.GuestRequest;
import com.gulfshore.pms.dto.request.OrderLineRequest;
import com.gulfshore.pms.dto.request.PaymentRequest;
import com.gulfshore.pms.dto.request.PlaceOrderRequest;
import com.gulfshore.pms.dto.request.ShiftRequest;
import com.gulfshore.pms.dto.request.TableReservationRequest;
import com.gulfshore.pms.dto.response.EmployeeResponse;
import com.gulfshore.pms.dto.response.FolioResponse;
import com.gulfshore.pms.dto.response.GuestResponse;
import com.gulfshore.pms.dto.response.MenuItemResponse;
import com.gulfshore.pms.dto.response.OrderResponse;
import com.gulfshore.pms.dto.response.ReservationResponse;
import com.gulfshore.pms.dto.response.TaskResponse;
import com.gulfshore.pms.entity.AppUser;
import com.gulfshore.pms.entity.Room;
import com.gulfshore.pms.entity.RoomType;
import com.gulfshore.pms.enums.ChargeOutlet;
import com.gulfshore.pms.enums.Department;
import com.gulfshore.pms.enums.OrderStatus;
import com.gulfshore.pms.enums.PaymentMethod;
import com.gulfshore.pms.enums.RatePlan;
import com.gulfshore.pms.enums.Role;
import com.gulfshore.pms.enums.TaskStatus;
import com.gulfshore.pms.enums.TaskType;
import com.gulfshore.pms.repository.AppUserRepository;
import com.gulfshore.pms.repository.GuestRepository;
import com.gulfshore.pms.repository.RoomRepository;
import com.gulfshore.pms.repository.RoomTypeRepository;
import com.gulfshore.pms.service.DiningService;
import com.gulfshore.pms.service.FolioService;
import com.gulfshore.pms.service.FrontDeskService;
import com.gulfshore.pms.service.GuestService;
import com.gulfshore.pms.service.HousekeepingService;
import com.gulfshore.pms.service.ReservationService;
import com.gulfshore.pms.service.StaffService;
import com.gulfshore.pms.service.impl.HousekeepingScheduler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.core.annotation.Order;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static com.gulfshore.pms.enums.RatePlan.BEST_AVAILABLE;
import static com.gulfshore.pms.enums.RatePlan.BREAKFAST_INCLUDED;
import static com.gulfshore.pms.enums.RatePlan.NON_REFUNDABLE;

/**
 * Fills an empty local database with a believable week so every screen has something to show:
 * guests, past stays, people in house (two leaving today, one with a balance to collect), arrivals,
 * future and cancelled bookings, folios, housekeeping tasks, kitchen orders, tables and the staff roster.
 *
 * <p>Everything goes through the real services, so the data obeys the same rules as the app. The past days
 * are replayed in order with the {@link DemoClock} moved back; rooms that guests leave are cleaned and
 * inspected before anyone else moves in. Runs once: it does nothing if there is already a guest.
 * Off in tests and in prod (app.demo-data).
 */
@Slf4j
@Component
@Order(2)
@ConditionalOnBooleanProperty("app.demo-data")
@RequiredArgsConstructor
public class DemoDataSeeder implements CommandLineRunner {

    private static final String CARD = "tok_visa";
    /** Password of the demo guests who can sign in to the booking site. */
    public static final String GUEST_PASSWORD = "Guest123!";

    private final DemoClock clock;
    private final GuestRepository guestRepository;
    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final RoomRepository roomRepository;
    private final RoomTypeRepository roomTypeRepository;
    private final GuestService guestService;
    private final ReservationService reservationService;
    private final FrontDeskService frontDeskService;
    private final FolioService folioService;
    private final HousekeepingService housekeepingService;
    private final HousekeepingScheduler housekeepingScheduler;
    private final DiningService diningService;
    private final StaffService staffService;

    private Map<String, Long> roomTypes;
    private Map<String, Long> menu;
    private Long housekeeper;

    @Override
    public void run(String... args) {
        if (guestRepository.count() > 0) {
            log.info("Demo data skipped: the database already has guests");
            return;
        }
        try {
            seed();
            log.info("Demo data seeded: log in as any <role>@gulfshore.test / Admin123!");
        } catch (RuntimeException e) {
            log.error("Demo data stopped part-way; the app still works. Empty the database to try again.", e);
        } finally {
            clock.backToNow();
        }
    }

    private void seed() {
        LocalDate today = clock.realToday();
        roomTypes = roomTypeRepository.findAll().stream().collect(Collectors.toMap(RoomType::getCode, RoomType::getId));
        menu = diningService.getMenu().stream().collect(Collectors.toMap(MenuItemResponse::name, MenuItemResponse::id));

        List<Long> housekeeping = addEmployees();
        housekeeper = staffService.getAll(Department.HOUSEKEEPING, Pageable.unpaged()).stream()
                .filter(e -> "housekeeper@gulfshore.test".equals(e.email()))
                .map(EmployeeResponse::id).findFirst().orElse(housekeeping.getFirst());
        List<GuestResponse> g = addGuests();
        // Two of them can sign in to the booking site: Amelia has a stay coming up, Sofia is in house
        guestLogin(g.get(0));
        guestLogin(g.get(6));

        // Last week, replayed day by day
        clock.travelTo(today.minusDays(6), LocalTime.of(15, 10));
        ReservationResponse hart = arrive(g.get(0), "GVK", today.minusDays(6), today.minusDays(3), 2, 0, BEST_AVAILABLE);
        ReservationResponse ortega = arrive(g.get(1), "BDQ", today.minusDays(6), today.minusDays(2), 2, 2, BREAKFAST_INCLUDED);

        clock.travelTo(today.minusDays(5), LocalTime.of(20, 40));
        folioService.postCharge(hart.id(), ChargeOutlet.RESTAURANT, "Driftwood: Gulf snapper, key lime pie", new BigDecimal("72.00"));

        clock.travelTo(today.minusDays(3), LocalTime.of(10, 50));
        leave(hart);

        clock.travelTo(today.minusDays(3), LocalTime.of(15, 30));
        ReservationResponse raman = arrive(g.get(2), "BDQ", today.minusDays(3), today, 2, 1, BEST_AVAILABLE);
        ReservationResponse lund = arrive(g.get(3), "BVS", today.minusDays(3), today, 2, 0, NON_REFUNDABLE);

        clock.travelTo(today.minusDays(2), LocalTime.of(11, 5));
        folioService.postCharge(ortega.id(), ChargeOutlet.SPA, "Couples massage, 60 min", new BigDecimal("280.00"));
        leave(ortega);

        clock.travelTo(today.minusDays(2), LocalTime.of(16, 0));
        ReservationResponse okafor = arrive(g.get(4), "GVK", today.minusDays(2), today.plusDays(2), 2, 0, BREAKFAST_INCLUDED);

        clock.travelTo(today.minusDays(1), LocalTime.of(14, 0));
        ReservationResponse whitmore = arrive(g.get(5), "PHS", today.minusDays(1), today.plusDays(4), 4, 2, BEST_AVAILABLE);

        clock.travelTo(today.minusDays(1), LocalTime.of(21, 15));
        folioService.postCharge(raman.id(), ChargeOutlet.MINIBAR, "Two mojitos, trail mix", new BigDecimal("31.00"));
        deliver(order(lund, "Gulf Snapper, Citrus Beurre Blanc", 2, "Key Lime Pie", 2));

        // Today, on the real clock
        clock.backToNow();
        FolioResponse ramanFolio = folioService.getByReservation(raman.id());
        folioService.pay(ramanFolio.id(), new PaymentRequest(PaymentMethod.CARD, ramanFolio.balance(), CARD));
        // Lund leaves today too and still owes for the stay's room service: the front desk collects it

        arrive(g.get(6), "GVK", today, today.plusDays(3), 1, 0, BEST_AVAILABLE);
        book(g.get(7), "BDQ", today, today.plusDays(2), 2, 2, BREAKFAST_INCLUDED);
        book(g.get(8), "GVK", today, today.plusDays(1), 2, 0, BEST_AVAILABLE);

        book(g.get(9), "BVS", today.plusDays(2), today.plusDays(5), 2, 1, BEST_AVAILABLE);
        book(g.get(10), "GVK", today.plusDays(7), today.plusDays(10), 2, 0, NON_REFUNDABLE);
        book(g.get(11), "PHS", today.plusDays(14), today.plusDays(17), 6, 0, BEST_AVAILABLE);
        book(g.get(0), "GVK", today.plusDays(30), today.plusDays(33), 2, 0, BREAKFAST_INCLUDED);
        // Cancelled tomorrow's stay (one night's fee) and one far enough ahead to be free
        reservationService.cancel(book(g.get(12), "BDQ", today.plusDays(1), today.plusDays(3), 2, 0, BEST_AVAILABLE).id());
        reservationService.cancel(book(g.get(13), "GVK", today.plusDays(10), today.plusDays(12), 2, 0, BEST_AVAILABLE).id());

        // Kitchen: one order waiting, one on the stove
        order(whitmore, "Stone Crab Claws", 2, "Mojito Pitcher", 1);
        diningService.updateStatus(order(okafor, "Crab Cake Benedict", 2, "Fresh-Squeezed Florida Orange Juice", 2).id(), OrderStatus.PREPARING);
        tables(today);

        // Housekeeping: this morning's stayovers, some already handed out, and a room out of order
        housekeepingScheduler.createStayoverTasks();
        List<TaskResponse> stayovers = tasks(today, TaskStatus.PENDING);
        for (int i = 0; i < stayovers.size(); i++) {
            Long who = i < 3 ? housekeeper : housekeeping.get(i % housekeeping.size());
            if (i < stayovers.size() - 1) {
                housekeepingService.assign(stayovers.get(i).id(), who);
            }
        }
        if (!stayovers.isEmpty()) {
            housekeepingService.start(stayovers.getFirst().id());
        }
        housekeepingService.reportMaintenance(room("812").getId(), "Balcony door sticks; the last guest mentioned it at check-out");

        roster(today);
    }

    private List<Long> addEmployees() {
        record Person(String first, String last, Department department, String position) { }
        return List.of(
                        new Person("Marisol", "Reyes", Department.HOUSEKEEPING, "Room Attendant"),
                        new Person("Tomás", "Herrera", Department.HOUSEKEEPING, "Room Attendant"),
                        new Person("Keisha", "Brown", Department.HOUSEKEEPING, "Housekeeping Supervisor"),
                        new Person("Dev", "Patel", Department.FRONT_OFFICE, "Night Auditor"),
                        new Person("Luca", "Bianchi", Department.FOOD_AND_BEVERAGE, "Sous Chef"),
                        new Person("Ana", "Souza", Department.FOOD_AND_BEVERAGE, "Server"),
                        new Person("Jade", "Nguyen", Department.SPA, "Massage Therapist"))
                .stream()
                .map(p -> staffService.create(new EmployeeRequest(p.first(), p.last(), p.department(), p.position(), null)))
                .filter(e -> e.department() == Department.HOUSEKEEPING)
                .map(EmployeeResponse::id)
                .toList();
    }

    private List<GuestResponse> addGuests() {
        return List.of(
                guest("Amelia", "Hart", "US", false, "FEATHER", null, "High floor, Gulf view"),
                guest("Rafael", "Ortega", "MX", false, null, null, "Crib for our youngest"),
                guest("Priya", "Raman", "IN", false, null, "Peanuts", null),
                guest("Henrik", "Lund", "SE", false, "FIRM", null, null),
                guest("Grace", "Okafor", "NG", false, null, "Shellfish", null),
                guest("Charles", "Whitmore", "GB", true, "FEATHER", null, "Champagne on arrival; quiet room away from the lift"),
                guest("Sofia", "Marchetti", "IT", false, null, null, null),
                guest("Daniel", "Kim", "US", false, null, null, "Late arrival, around 11 pm"),
                guest("Claire", "Dubois", "FR", false, null, "Gluten", null),
                guest("Marcus", "Bell", "US", true, null, null, "Anniversary: flowers in the room"),
                guest("Hannah", "Schultz", "DE", false, null, null, null),
                guest("Tyler", "Brooks", "US", false, null, null, null),
                guest("Olivia", "Grant", "CA", false, null, null, null),
                guest("Noah", "Fitzgerald", "IE", false, null, null, null));
    }

    private GuestResponse guest(String first, String last, String nationality, boolean vip,
                                String pillow, String allergies, String requests) {
        String email = (first + "." + last).toLowerCase() + "@example.com";
        LocalDate born = LocalDate.of(1960 + (first.length() * 7 + last.length() * 3) % 40, 1 + last.length() % 12, 1 + first.length() * 2);
        return guestService.create(new GuestRequest(first, last, email, "+1 239 555 01" + (10 + last.length() * 3),
                nationality, born, vip, pillow, allergies, requests));
    }

    private void guestLogin(GuestResponse guest) {
        AppUser user = new AppUser();
        user.setEmail(guest.email());
        user.setPasswordHash(passwordEncoder.encode(GUEST_PASSWORD));
        user.setRole(Role.GUEST);
        userRepository.save(user);
    }

    private ReservationResponse book(GuestResponse guest, String type, LocalDate in, LocalDate out,
                                     int adults, int children, RatePlan plan) {
        return reservationService.create(new CreateReservationRequest(guest.id(), roomTypes.get(type), in, out, adults, children, plan));
    }

    private ReservationResponse arrive(GuestResponse guest, String type, LocalDate in, LocalDate out,
                                       int adults, int children, RatePlan plan) {
        ReservationResponse booked = book(guest, type, in, out, adults, children, plan);
        frontDeskService.checkIn(booked.id());
        return booked;
    }

    /** Settle the folio, check out, and turn the room around so the next guest can have it. */
    private void leave(ReservationResponse stay) {
        FolioResponse folio = folioService.getByReservation(stay.id());
        folioService.pay(folio.id(), new PaymentRequest(PaymentMethod.CARD, folio.balance(), CARD));
        frontDeskService.checkOut(stay.id());
        LocalDate day = LocalDate.now(clock);
        TaskResponse clean = tasks(day, TaskStatus.PENDING).stream()
                .filter(t -> t.roomId().equals(stay.roomId()) && t.type() == TaskType.DEPARTURE_CLEAN)
                .findFirst().orElseThrow();
        housekeepingService.assign(clean.id(), housekeeper);
        housekeepingService.start(clean.id());
        housekeepingService.complete(clean.id());
        housekeepingService.inspect(clean.id());
    }

    private OrderResponse order(ReservationResponse stay, String item, int quantity, String other, int otherQuantity) {
        return diningService.placeOrder(new PlaceOrderRequest(stay.id(), List.of(
                new OrderLineRequest(menu.get(item), quantity), new OrderLineRequest(menu.get(other), otherQuantity)), null));
    }

    private void deliver(OrderResponse order) {
        diningService.updateStatus(order.id(), OrderStatus.PREPARING);
        diningService.updateStatus(order.id(), OrderStatus.DELIVERED);
    }

    private void tables(LocalDate today) {
        record Table(int day, int hour, int minute, String name, int party, String notes) { }
        List.of(new Table(0, 19, 0, "Okafor, party of 2", 2, "Shellfish allergy"),
                        new Table(0, 19, 30, "Whitmore, party of 6", 6, "VIP; terrace if the weather holds"),
                        new Table(0, 20, 30, "Alvarez, party of 4", 4, "Walk-in regulars, not staying"),
                        new Table(1, 18, 30, "Marchetti, party of 1", 1, null),
                        new Table(1, 20, 0, "Kim, party of 2", 2, "Birthday: candle on dessert"))
                .forEach(t -> diningService.bookTable(new TableReservationRequest(t.name(), t.party(),
                        today.plusDays(t.day()).atTime(t.hour(), t.minute()), t.notes())));
    }

    /** This week, Monday to Sunday: everyone works five days. The night auditor's shifts end the next morning. */
    private void roster(LocalDate today) {
        LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        List<EmployeeResponse> people = staffService.getAll(null, Pageable.unpaged()).stream()
                .filter(EmployeeResponse::active).toList();
        for (int p = 0; p < people.size(); p++) {
            EmployeeResponse e = people.get(p);
            LocalTime[] hours = switch (e.department()) {
                case HOUSEKEEPING -> new LocalTime[]{LocalTime.of(8, 0), LocalTime.of(16, 0)};
                case FOOD_AND_BEVERAGE -> p % 2 == 0
                        ? new LocalTime[]{LocalTime.of(6, 0), LocalTime.of(14, 0)}
                        : new LocalTime[]{LocalTime.of(15, 0), LocalTime.of(23, 0)};
                case FRONT_OFFICE -> "Night Auditor".equals(e.position())
                        ? new LocalTime[]{LocalTime.of(23, 0), LocalTime.of(7, 0)}
                        : new LocalTime[]{LocalTime.of(7, 0), LocalTime.of(15, 0)};
                case SPA -> new LocalTime[]{LocalTime.of(10, 0), LocalTime.of(18, 0)};
                default -> new LocalTime[]{LocalTime.of(9, 0), LocalTime.of(17, 0)};
            };
            for (int d = 0; d < 7; d++) {
                // two days off, staggered so the week is covered
                if (d == p % 7 || d == (p + 3) % 7) {
                    continue;
                }
                staffService.addShift(new ShiftRequest(e.id(), monday.plusDays(d), hours[0], hours[1], null));
            }
        }
    }

    private List<TaskResponse> tasks(LocalDate day, TaskStatus status) {
        return housekeepingService.getTasks(day, status, Pageable.unpaged()).getContent();
    }

    private Room room(String number) {
        return roomRepository.findAll().stream().filter(r -> number.equals(r.getNumber())).findFirst().orElseThrow();
    }
}
