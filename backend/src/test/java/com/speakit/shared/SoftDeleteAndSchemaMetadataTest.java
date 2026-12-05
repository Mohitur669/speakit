package com.speakit.shared;

import com.speakit.auth.entity.OtpVerification;
import com.speakit.auth.entity.PendingRegistration;
import com.speakit.billing.entity.Payment;
import com.speakit.billing.entity.Subscription;
import com.speakit.billing.entity.WebhookEvent;
import com.speakit.contact.entity.ContactSubmission;
import com.speakit.notification.entity.LogBackupAudit;
import com.speakit.parameter.entity.SystemParameter;
import com.speakit.stt.entity.LiveSessionTurn;
import com.speakit.stt.entity.SpeechToTextRequest;
import com.speakit.tts.entity.TtsHistory;
import com.speakit.user.entity.User;
import com.speakit.user.entity.UserAvatarHistory;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class SoftDeleteAndSchemaMetadataTest {

    private record EntitySpec(Class<?> entityClass, String expectedSchema, String expectedTable, boolean hasSequence, boolean hasVersion) {}

    private static final List<EntitySpec> ENTITY_SPECS = List.of(
            new EntitySpec(User.class, "speakit_user", "t_users", true, true),
            new EntitySpec(UserAvatarHistory.class, "speakit_user", "t_user_avatar_history", true, true),
            new EntitySpec(OtpVerification.class, "speakit_user", "t_otp_verifications", true, true),
            new EntitySpec(PendingRegistration.class, "speakit_user", "t_pending_registrations", true, true),
            new EntitySpec(TtsHistory.class, "speakit_tts", "t_tts_history", true, true),
            new EntitySpec(SpeechToTextRequest.class, "speakit_stt", "t_speech_to_text_requests", true, true),
            new EntitySpec(LiveSessionTurn.class, "speakit_stt", "t_live_session_turns", true, true),
            new EntitySpec(Subscription.class, "speakit_acc", "t_subscriptions", true, true),
            new EntitySpec(Payment.class, "speakit_acc", "t_payments", true, true),
            new EntitySpec(WebhookEvent.class, "speakit_acc", "t_webhook_events", true, false),
            new EntitySpec(SystemParameter.class, "speakit_common", "t_system_parameters", false, true),
            new EntitySpec(ContactSubmission.class, "speakit_common", "t_contact_submissions", true, true),
            new EntitySpec(LogBackupAudit.class, "speakit_common", "t_log_backup_audits", true, true)
    );

    @Test
    void allEntitiesUseApprovedSchemas_tPrefix_sqlRestriction_sqlDelete_andTemporalColumns() {
        for (EntitySpec spec : ENTITY_SPECS) {
            Class<?> clazz = spec.entityClass();
            Table table = clazz.getAnnotation(Table.class);
            assertNotNull(table, clazz.getSimpleName() + " must define @Table");
            assertEquals(spec.expectedSchema(), table.schema(), clazz.getSimpleName() + " schema mismatch");
            assertEquals(spec.expectedTable(), table.name(), clazz.getSimpleName() + " table name mismatch");

            SQLRestriction restriction = clazz.getAnnotation(SQLRestriction.class);
            assertNotNull(restriction, clazz.getSimpleName() + " must define @SQLRestriction");
            assertEquals("effective_end_date IS NULL", restriction.value(), clazz.getSimpleName() + " restriction value mismatch");

            SQLDelete sqlDelete = clazz.getAnnotation(SQLDelete.class);
            assertNotNull(sqlDelete, clazz.getSimpleName() + " must define @SQLDelete");
            String qualifiedTable = spec.expectedSchema() + "." + spec.expectedTable();
            assertTrue(sqlDelete.sql().startsWith("UPDATE " + qualifiedTable + " SET effective_end_date = COALESCE(effective_end_date, CURRENT_TIMESTAMP)"),
                    clazz.getSimpleName() + " @SQLDelete SQL must soft-delete via COALESCE: " + sqlDelete.sql());
            if (spec.hasVersion()) {
                assertTrue(sqlDelete.sql().contains("version = ?"),
                        clazz.getSimpleName() + " is versioned so @SQLDelete must predicate on version = ?");
            }

            if (spec.hasSequence()) {
                Field idField = findField(clazz, "id");
                assertNotNull(idField, clazz.getSimpleName() + " missing id field");
                SequenceGenerator seq = idField.getAnnotation(SequenceGenerator.class);
                assertNotNull(seq, clazz.getSimpleName() + " missing @SequenceGenerator");
                assertEquals(spec.expectedSchema(), seq.schema(), clazz.getSimpleName() + " sequence schema mismatch");
            }

            assertNotNull(findField(clazz, "effectiveStartDate"), clazz.getSimpleName() + " missing effectiveStartDate");
            assertNotNull(findField(clazz, "effectiveEndDate"), clazz.getSimpleName() + " missing effectiveEndDate");
        }
    }

    @Test
    void noNonAccountDeleteRepositoryOrServiceIssuesHardDelete() throws Exception {
        Path mainJava = Path.of("src/main/java/com/speakit");
        try (var stream = Files.walk(mainJava)) {
            List<Path> repoFiles = stream
                    .filter(p -> p.toString().endsWith("Repository.java"))
                    .toList();

            assertFalse(repoFiles.isEmpty());
            Pattern deleteJpqlPattern = Pattern.compile("@Query\\s*\\(\\s*\"[^\"]*\\bDELETE\\s+FROM\\b", Pattern.CASE_INSENSITIVE);
            for (Path repo : repoFiles) {
                String content = Files.readString(repo);
                // Normal JPQL DELETE FROM is forbidden; only explicit native DPDP purge queries named hardDelete* are allowed
                Matcher jpqlMatcher = deleteJpqlPattern.matcher(content);
                assertFalse(jpqlMatcher.find(),
                        "Non-native JPQL DELETE FROM forbidden in " + repo.getFileName());

                // Any native DELETE FROM in a repository must be an explicit hardDelete method
                String[] lines = content.split("\\R");
                for (int i = 0; i < lines.length; i++) {
                    if (lines[i].toUpperCase().contains("DELETE FROM")) {
                        String context = String.join("\n", List.of(
                                lines[i],
                                i + 1 < lines.length ? lines[i + 1] : "",
                                i + 2 < lines.length ? lines[i + 2] : ""
                        ));
                        assertTrue(context.contains("nativeQuery = true") && context.contains("hardDelete"),
                                "Every DELETE FROM query must be explicit native hardDelete* for DPDP account purge in " + repo.getFileName());
                    }
                }
            }
        }

        // Only AuthService.deleteAccount is allowed to call audioStorageService.deleteAudio / avatarStorageService.deleteAvatar / hardDelete*
        Path historyController = mainJava.resolve("tts/controller/HistoryController.java");
        String historyContent = Files.readString(historyController);
        assertFalse(historyContent.contains("deleteAudio("), "HistoryController must retain R2 audio objects on soft-delete");
        assertFalse(historyContent.contains("hardDelete"), "HistoryController must not call hardDelete");

        Path sttController = mainJava.resolve("stt/controller/SttController.java");
        String sttContent = Files.readString(sttController);
        assertFalse(sttContent.contains("deleteByRequestId("), "SttController must soft-delete live turns");
    }

    @Test
    void flywayV3MigrationCreatesApprovedSchemas_tTables_sequences_andTemporalColumns() throws Exception {
        Path v3Path = Path.of("src/main/resources/db/migration/V3__schema_segregation_and_soft_delete.sql");
        assertTrue(Files.exists(v3Path), "Additive Flyway migration V3 must exist");
        String v3 = Files.readString(v3Path);

        for (String schema : List.of("speakit_user", "speakit_tts", "speakit_stt", "speakit_acc", "speakit_common")) {
            assertTrue(v3.contains("CREATE SCHEMA IF NOT EXISTS " + schema), "Missing schema creation for " + schema);
        }

        for (EntitySpec spec : ENTITY_SPECS) {
            assertTrue(v3.contains(spec.expectedSchema() + "." + spec.expectedTable()),
                    "V3 must configure " + spec.expectedSchema() + "." + spec.expectedTable());
        }
        assertTrue(v3.contains("effective_start_date"), "V3 must add effective_start_date");
        assertTrue(v3.contains("effective_end_date"), "V3 must add effective_end_date");
    }

    private Field findField(Class<?> clazz, String name) {
        Class<?> current = clazz;
        while (current != null && current != Object.class) {
            try {
                return current.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
                current = current.getSuperclass();
            }
        }
        return null;
    }
}
