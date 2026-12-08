package org.dodds.nfrapi.org;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrgDto {
    private UUID id;
    private String name;
    private String slug;
    private boolean personal;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
