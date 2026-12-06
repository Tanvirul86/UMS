package ums.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ums.model.ImpEvent;
import ums.repo.ImpEventRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

/** Upcoming important events (dashboard card "Upcoming Imp Events" and its page). */
@Service
public class ImpEventService {

    @Autowired
    private ImpEventRepository repository;

    /** The next events from today on, soonest first (at most 10, for the dashboard). */
    @Transactional(readOnly = true)
    public List<ImpEvent> nextEvents(LocalDate today) {
        return repository.findTop10ByEventDateGreaterThanEqualOrderByEventDateAscIdAsc(today);
    }

    @Transactional(readOnly = true)
    public List<ImpEvent> upcoming(LocalDate today) {
        return repository.findByEventDateGreaterThanEqualOrderByEventDateAscIdAsc(today);
    }

    /** Past events, most recent first (at most 50). */
    @Transactional(readOnly = true)
    public List<ImpEvent> past(LocalDate today) {
        return repository.findTop50ByEventDateLessThanOrderByEventDateDescIdDesc(today);
    }

    @Transactional(readOnly = true)
    public Optional<ImpEvent> get(Long id) {
        return id == null ? Optional.empty() : repository.findById(id);
    }

    /** Adds (id null) or changes an event. Returns an error or null. */
    @Transactional
    public String save(Long id, String title, LocalDate date, String time, String venue, Long userId, String userName) {
        String t = clean(title);
        if (t == null) return "Enter the event.";
        if (date == null) return "Select the date.";
        if (t.length() > 200) return "The event can be at most 200 characters.";
        String tm = clean(time), v = clean(venue);
        if (tm != null && tm.length() > 40) return "The time can be at most 40 characters.";
        if (v != null && v.length() > 150) return "The venue can be at most 150 characters.";
        ImpEvent event = id == null ? new ImpEvent() : repository.findById(id).orElse(null);
        if (event == null) return "The event no longer exists.";
        event.setTitle(t);
        event.setEventDate(date);
        event.setEventTime(tm);
        event.setVenue(v);
        event.setUpdatedBy(userId);
        event.setUpdatedByName(userName);
        event.setUpdatedAt(LocalDateTime.now());
        repository.save(event);
        return null;
    }

    @Transactional
    public void delete(Long id) {
        repository.findById(id).ifPresent(repository::delete);
    }

    /** "Today", "Tomorrow", "in 4 days" (or "2 days ago" for a past date). */
    public static String whenLabel(LocalDate date, LocalDate today) {
        long days = ChronoUnit.DAYS.between(today, date);
        if (days == 0) return "Today";
        if (days == 1) return "Tomorrow";
        if (days == -1) return "Yesterday";
        return days > 0 ? "in " + days + " days" : (-days) + " days ago";
    }

    private static String clean(String s) {
        if (s == null) return null;
        String t = s.replaceAll("\\s+", " ").trim();
        return t.isEmpty() ? null : t;
    }
}
