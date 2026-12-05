package com.speakit.contact.entity;
import com.speakit.shared.entity.SoftDeletableEntity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

@Entity
@Table(name = "t_contact_submissions", schema = "speakit_common")
@SQLRestriction("effective_end_date IS NULL")
@SQLDelete(sql = "UPDATE speakit_common.t_contact_submissions SET effective_end_date = COALESCE(effective_end_date, CURRENT_TIMESTAMP) WHERE id = ? AND version = ?")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class ContactSubmission extends SoftDeletableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "contact_seq")
    @SequenceGenerator(
        name = "contact_seq",
        sequenceName = "contact_seq",
        schema = "speakit_common",
        allocationSize = 50
    )
    private Long id;

    @Column(name = "first_name", nullable = false, length = 50)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 50)
    private String lastName;

    @Column(nullable = false, length = 100)
    private String email;

    @Column(nullable = false, length = 50)
    private String topic;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;
}
