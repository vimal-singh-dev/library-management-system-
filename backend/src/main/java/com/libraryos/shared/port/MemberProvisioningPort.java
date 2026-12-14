package com.libraryos.shared.port;

import java.util.UUID;

public interface MemberProvisioningPort {
    void createPendingOrActiveMember(UUID userId, UUID institutionId, UUID branchId, String memberType, boolean activeImmediately);
}
