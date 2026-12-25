package locker.features.kiosk.infrastructure;

import com.fasterxml.jackson.databind.ObjectMapper;

import locker.features.card.persistence.entity.CardAccountEntity;
import locker.features.card.persistence.repository.CardAccountRepository;
import locker.features.kiosk.persistence.entity.KioskSettingEntity;
import locker.features.kiosk.persistence.entity.LegacyImportEntity;
import locker.features.kiosk.persistence.entity.LockerEntity;
import locker.features.kiosk.persistence.entity.RentalEntity;
import locker.features.kiosk.persistence.repository.KioskSettingRepository;
import locker.features.kiosk.persistence.repository.LegacyImportRepository;
import locker.features.kiosk.persistence.repository.LockerRepository;
import locker.features.kiosk.persistence.repository.RentalRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Component
public class LegacyKioskImporter implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(LegacyKioskImporter.class);
    private static final String IMPORT_KEY = "kiosk-json-v1";

    private final ObjectMapper objectMapper;
    private final LockerRepository lockers;
    private final RentalRepository rentals;
    private final CardAccountRepository cards;
    private final KioskSettingRepository settings;
    private final LegacyImportRepository imports;
    private final String configuredPath;

    public LegacyKioskImporter(
            ObjectMapper objectMapper,
            LockerRepository lockers,
            RentalRepository rentals,
            CardAccountRepository cards,
            KioskSettingRepository settings,
            LegacyImportRepository imports,
            @Value("${locker.legacy-json-path:}") String configuredPath) {
        this.objectMapper = objectMapper;
        this.lockers = lockers;
        this.rentals = rentals;
        this.cards = cards;
        this.settings = settings;
        this.imports = imports;
        this.configuredPath = configuredPath;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (imports.existsById(IMPORT_KEY)) return;
        Path source = findSource();
        if (source == null) {
            log.info("No legacy kiosk.json found; PostgreSQL defaults will be used.");
            return;
        }
        if (rentals.count() > 0 || cards.count() > 0)
            throw new IllegalStateException(
                    "Legacy JSON import refused: PostgreSQL already contains rental/card data.");

        LegacyState state;
        try {
            state = objectMapper.readValue(source.toFile(), LegacyState.class);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read legacy kiosk data from " + source, e);
        }

        importState(state);
        imports.save(
                new LegacyImportEntity(
                        IMPORT_KEY, source.toAbsolutePath().toString(), Instant.now()));
        log.info("Imported legacy kiosk data from {}", source.toAbsolutePath());
    }

    private void importState(LegacyState state) {
        for (LegacyLocker legacy : state.lockers) {
            lockers.findById(legacy.id)
                    .ifPresentOrElse(
                            locker -> {
                                locker.setSize(legacy.size);
                                locker.setRate(legacy.rate);
                            },
                            () ->
                                    lockers.save(
                                            new LockerEntity(legacy.id, legacy.size, legacy.rate)));

            if (legacy.rental != null) {
                ensureCard(legacy.rental.cardId);
                rentals.save(
                        new RentalEntity(
                                legacy.id,
                                legacy.rental.cardId,
                                Instant.parse(legacy.rental.startAt),
                                legacy.rate,
                                legacy.rental.paid,
                                RentalEntity.Status.ACTIVE));
            }
        }

        KioskSettingEntity setting =
                settings.findById((short) 1)
                        .orElseThrow(
                                () ->
                                        new IllegalStateException(
                                                "Missing default kiosk settings row."));
        setting.setOffsetMinutes(state.offsetMinutes);

        for (LegacyDone done : state.history) {
            ensureCard(done.cardId);
            LockerEntity locker =
                    lockers.findById(done.lockerId)
                            .orElseThrow(
                                    () ->
                                            new IllegalStateException(
                                                    "Unknown locker in legacy history: "
                                                            + done.lockerId));
            RentalEntity rental =
                    new RentalEntity(
                            done.lockerId,
                            done.cardId,
                            Instant.parse(done.startAt),
                            locker.getRate(),
                            done.total,
                            RentalEntity.Status.ACTIVE);
            rental.complete(
                    Instant.parse(done.endAt), done.minutes, done.hours, done.total, done.total);
            rentals.save(rental);
        }
    }

    private void ensureCard(String cardId) {
        if (!cards.existsById(cardId)) cards.saveAndFlush(new CardAccountEntity(cardId));
    }

    private Path findSource() {
        if (configuredPath != null && !configuredPath.isBlank()) {
            Path path = Path.of(configuredPath).toAbsolutePath().normalize();
            return Files.isRegularFile(path) ? path : null;
        }
        List<Path> candidates =
                List.of(Path.of("backend", "data", "kiosk.json"), Path.of("data", "kiosk.json"));
        for (Path candidate : candidates) {
            Path absolute = candidate.toAbsolutePath().normalize();
            if (Files.isRegularFile(absolute)) return absolute;
        }
        return null;
    }

    public static class LegacyState {
        public List<LegacyLocker> lockers = new ArrayList<>();
        public List<LegacyDone> history = new ArrayList<>();
        public long offsetMinutes;
    }

    public static class LegacyLocker {
        public int id;
        public String size;
        public long rate;
        public LegacyRental rental;
    }

    public static class LegacyRental {
        public String cardId;
        public String startAt;
        public long paid;
    }

    public static class LegacyDone {
        public int lockerId;
        public String cardId;
        public String startAt;
        public String endAt;
        public long minutes;
        public long hours;
        public long total;
    }
}
