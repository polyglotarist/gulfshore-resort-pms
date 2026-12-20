package com.gulfshore.pms.service.impl;

import com.gulfshore.pms.dto.request.SendReceiptRequest;
import com.gulfshore.pms.dto.response.OrderLineResponse;
import com.gulfshore.pms.dto.response.ReceiptResponse;
import com.gulfshore.pms.dto.response.ReceiptSentResponse;
import com.gulfshore.pms.entity.Guest;
import com.gulfshore.pms.enums.ReceiptChannel;
import com.gulfshore.pms.exception.BusinessRuleException;
import com.gulfshore.pms.exception.ResourceNotFoundException;
import com.gulfshore.pms.integration.MessageGateway;
import com.gulfshore.pms.repository.RoomServiceOrderRepository;
import com.gulfshore.pms.service.DiningService;
import com.gulfshore.pms.service.ReceiptDeliveryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.format.DateTimeFormatter;
import java.util.Currency;
import java.util.Locale;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReceiptDeliveryServiceImpl implements ReceiptDeliveryService {

    private static final Pattern EMAIL = Pattern.compile("[^\\s@,;<>\"]+@[^\\s@,;<>\"]+\\.[^\\s@,;<>\".]+");
    private static final Pattern INTERNATIONAL_NUMBER = Pattern.compile("\\+[1-9]\\d{7,14}");
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("MMM d, yyyy, h:mm a", Locale.US);

    private final RoomServiceOrderRepository orderRepository;
    private final DiningService diningService;
    private final MessageGateway messageGateway;
    private final Clock clock;

    @Override
    public ReceiptSentResponse send(Long orderId, SendReceiptRequest request) {
        ReceiptResponse receipt = diningService.receipt(orderId);   // refuses an order that isn't delivered yet
        Guest guest = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderId))
                .getReservation().getGuest();

        boolean email = request.channel() == ReceiptChannel.EMAIL;
        String to = email ? emailAddress(request.to(), guest) : mobileNumber(request.to(), guest);
        String message = email ? emailBody(receipt) : textBody(receipt);
        if (email) {
            messageGateway.sendEmail(to, "Your Gulfshore Resort receipt " + receipt.receiptNumber(), message);
        } else {
            messageGateway.sendText(to, message);
        }
        log.info("Receipt {} sent by {}", receipt.receiptNumber(), request.channel());
        return new ReceiptSentResponse(request.channel(), email ? maskEmail(to) : maskNumber(to), message,
                messageGateway.simulated());
    }

    private static String emailAddress(String typed, Guest guest) {
        if (isBlank(typed)) {
            if (guest.isAnonymised()) {
                throw new BusinessRuleException("There is no email address on the guest's profile; enter one");
            }
            return guest.getEmail();
        }
        String address = typed.strip();
        if (!EMAIL.matcher(address).matches()) {
            throw new BusinessRuleException("That is not a valid email address");
        }
        return address;
    }

    /** Guests' numbers are free text, so spaces and dashes are dropped and ten digits are taken as a US number. */
    private static String mobileNumber(String typed, Guest guest) {
        String raw = isBlank(typed) ? guest.getPhone() : typed;
        if (isBlank(raw)) {
            throw new BusinessRuleException("There is no mobile number on the guest's profile; enter one");
        }
        String number = raw.replaceAll("[\\s().-]", "");
        if (number.matches("\\d{10}")) {
            number = "+1" + number;
        } else if (number.matches("1\\d{10}")) {
            number = "+" + number;
        }
        if (!INTERNATIONAL_NUMBER.matcher(number).matches()) {
            throw new BusinessRuleException("That is not a valid mobile number; outside the US, start with + and the country code");
        }
        return number;
    }

    private String emailBody(ReceiptResponse r) {
        StringBuilder body = new StringBuilder("""
                Gulfshore Resort
                Room service receipt %s

                Guest: %s
                Room: %s
                Booking: %s
                Delivered: %s

                """.formatted(r.receiptNumber(), r.guestName(), r.roomNumber(), r.confirmationCode(),
                WHEN.format(r.deliveredAt().atZone(clock.getZone()))));
        for (OrderLineResponse line : r.lines()) {
            body.append("%d x %s: %s\n".formatted(line.quantity(), line.menuItemName(), money(line.lineTotal(), r)));
        }
        return body.append("""

                Subtotal: %s
                Tax: %s
                Total: %s
                %s

                Thank you for staying with us.
                """.formatted(money(r.subtotal(), r), money(r.tax(), r), money(r.total(), r), settlement(r))).toString();
    }

    private static String textBody(ReceiptResponse r) {
        return "Gulfshore Resort receipt %s: room service, room %s, total %s incl. %s tax. %s".formatted(
                r.receiptNumber(), r.roomNumber(), money(r.total(), r), money(r.tax(), r), settlement(r));
    }

    private static String settlement(ReceiptResponse r) {
        String paid = switch (r.settlement()) {
            case ROOM_CHARGE -> "Charged to your room, payable at check-out.";
            case CARD -> "Paid by card.";
            case CASH -> "Paid in cash.";
        };
        return r.paymentRef() == null ? paid : paid + " Ref " + r.paymentRef() + ".";
    }

    private static String money(BigDecimal amount, ReceiptResponse r) {
        NumberFormat format = NumberFormat.getCurrencyInstance(Locale.US);
        format.setCurrency(Currency.getInstance(r.currency()));
        return format.format(amount);
    }

    private static String maskEmail(String email) {
        return email.charAt(0) + "•••" + email.substring(email.indexOf('@'));
    }

    private static String maskNumber(String number) {
        return "••• " + number.substring(number.length() - 4);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
