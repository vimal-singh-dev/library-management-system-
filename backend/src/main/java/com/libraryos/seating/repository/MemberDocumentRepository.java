package com.libraryos.seating.repository;

import com.libraryos.seating.domain.MemberDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface MemberDocumentRepository extends JpaRepository<MemberDocument, UUID> {
    List<MemberDocument> findByMemberIdOrderByUploadedAtDesc(UUID memberId);
}
