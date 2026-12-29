package mortis.modules.calendar;

import java.io.IOException;
import java.net.URISyntaxException;
import java.time.LocalDateTime;
import java.util.List;

import com.google.api.services.calendar.model.Event;

import mortis.core.Command;
import mortis.core.Module;
import mortis.speech.SpeechOutput;

public class CalendarModule implements Module {

    private CalendarHandler handler;

    @Override
    public String execute(Command command, SpeechOutput speechOutput) throws IOException, URISyntaxException {
        switch (command.getAction()) {
            case "get_today_events":
                try {
                    List<Event> events = getHandler().getTodayEvents();
                    return formatEvents(events);
                } catch (Exception e) {
                    return calendarFailure(e);
                }
            case "create_event":
                try {
                    Event event = getHandler().createEvent(
                            command.get("summary").toString(),
                            parseDateTime(command.get("start")),
                            parseDateTime(command.get("end")));
                    return "I will add this to your calendar with the summary: "  + event.getSummary();
                } catch (Exception e) {
                    return calendarFailure(e);
                }
            default:
                return "Something went wrong with actions";
          
        }
    }

    private CalendarHandler getHandler() throws Exception {
        if (handler == null) {
            handler = new CalendarHandler();
        }
        return handler;
    }

    private String calendarFailure(Exception e) {
        System.err.println("Calendar request failed: " + e.getMessage());
        return "Calendar isn't available: " + e.getMessage();
    }

    @Override
    public String getName() {
        return "calendar";
    } 

    @Override
    public String getDescription() {
        return """
            - get_today_events: Read today's events. Params may be empty.
            - create_event: Create an event. Params must include:
              - "summary": a short title
              - "start": local ISO-8601 datetime, format "yyyy-MM-ddTHH:mm:ss"
              - "end": local ISO-8601 datetime in the same format
              Use CURRENT_DATETIME to resolve relative dates. If no duration or
              end time is given, set "end" to "start" plus one hour.
            """;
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