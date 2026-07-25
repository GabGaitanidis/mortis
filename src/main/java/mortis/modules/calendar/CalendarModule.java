package mortis.modules.calendar;

import java.io.IOException;
import java.net.URISyntaxException;
import java.time.LocalDateTime;
import java.util.List;

import com.google.api.services.calendar.model.Event;

import mortis.core.Command;
import mortis.core.Module;
import mortis.speech.TtsBridge;

public class CalendarModule implements Module {

    private CalendarHandler handler;

    public CalendarModule() {
        try {
            this.handler = new CalendarHandler();
        } catch (Exception e) {
            System.err.println("Failed to initialize CalendarHandler: " + e.getMessage());
        }
    }

    @Override
    public String execute(Command command, TtsBridge ttsBridge) throws IOException, URISyntaxException {
        if (handler == null) {
            return "Calendar isn't available right now.";
        }

        switch (command.getAction()) {
            case "get_today_events":
                try {
                    List<Event> events = handler.getTodayEvents();
                    return formatEvents(events);
                } catch (Exception e) {
                    System.out.println(e.getMessage());
                    return "I couldn't reach your calendar.";
                }
            case "create_event":
                try {
                    Event event = handler.createEvent(command.get("summary").toString(), parseDateTime(command.get("start")), parseDateTime(command.get("end")));
                    return "I will add this to your calendar with the summary: "  + event.getSummary();
                } catch (Exception e) {
                    System.out.println(e.getMessage());
                    return "I cant add this to your calendar";
                }
            default:
                return "Something went wrong with actions";
          
        }
    }


    @Override
    public String getName() {
        return "calendar";
    } 

    @Override
    public String getDescription() {
        return "- get_today_events: params may be empty. Use this when the user asks what's on their schedule/calendar today.\n" + //
                        "  - create_event: params MUST include:\n" + //
                        "    - \"summary\" (string): a short title for the event\n" + //
                        "    - \"start\" (string): exact ISO-8601 local datetime, format \"yyyy-MM-ddTHH:mm:ss\" — e.g. \"2026-07-11T15:30:00\"\n" + //
                        "    - \"end\" (string): same format as \"start\"\n" + //
                        "    Do NOT include a timezone offset or the letter \"Z\" — local time only, no suffix.\n" + //
                        "    Use CURRENT_DATETIME (provided in context) to resolve relative dates/times like \"today\", \"tomorrow\",\n" + //
                        "    \"in an hour\", or a bare time with no date.\n" + //
                        "    If no duration or end time is given, set \"end\" to \"start\" plus 1 hour.\n" + //
                        "      - Use when the request is unclear or doesn't fit any other module.";
    }





    private String formatEvents(List<Event> events) {
        if (events == null || events.isEmpty()) {
            return "You have no events today.";
        }

        StringBuilder response = new StringBuilder("Here's what you have today: ");
        for (Event event : events) {
            String time = formatEventTime(event);
            response.append(event.getSummary()).append(" at ").append(time).append(". ");
        }
        return response.toString();
    }

    private String formatEventTime(Event event) {
        if (event.getStart().getDateTime() == null) {
            return "all day";
        }

        long millis = event.getStart().getDateTime().getValue();
        java.time.Instant instant = java.time.Instant.ofEpochMilli(millis);
        java.time.ZonedDateTime zoned = instant.atZone(java.time.ZoneId.systemDefault());

        return java.time.format.DateTimeFormatter.ofPattern("h:mm a").format(zoned);
    }

   private LocalDateTime parseDateTime(Object value) {
        if (value == null) {
            throw new IllegalArgumentException("Missing datetime value");
        }
        String str = value.toString().trim();
        try {
            return LocalDateTime.parse(str);
        } catch (java.time.format.DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid datetime format: " + str, e);
        }
    }
}