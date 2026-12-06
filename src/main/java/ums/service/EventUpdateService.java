package ums.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ums.model.EventUpdate;
import ums.repo.EventUpdateRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** The daily Event Update: one pasted message per date (see EventUpdateParser for the format). */
@Service
public class EventUpdateService {

    /** Longer than any real day's message; keeps a stray paste from filling the table. */
    public static final int MAX_LENGTH = 20000;

    @Autowired
    private EventUpdateRepository repository;

    @Transactional(readOnly = true)
    public Optional<EventUpdate> forDate(LocalDate date) {
        return repository.findByEventDate(date);
    }

    @Transactional(readOnly = true)
    public List<EventUpdate> recent() {
        return repository.findTop30ByOrderByEventDateDesc();
    }

    /** Saves the message for the date; an empty message removes that date's update. Returns an error or null. */
    @Transactional
    public String save(LocalDate date, String text, Long userId, String userName) {
        if (date == null) return "Select a date.";
        String body = text == null ? "" : text.replace("\r\n", "\n").strip();
        if (body.length() > MAX_LENGTH) return "The message is too long (at most " + MAX_LENGTH + " characters).";

        EventUpdate update = repository.findByEventDate(date).orElse(null);
        if (body.isEmpty()) {
            if (update != null) repository.delete(update);
            return null;
        }
        if (update == null) {
            update = new EventUpdate();
            update.setEventDate(date);
        }
        update.setRawText(body);
        update.setUpdatedBy(userId);
        update.setUpdatedByName(userName);
        update.setUpdatedAt(LocalDateTime.now());
        repository.save(update);
        return null;
    }
}
