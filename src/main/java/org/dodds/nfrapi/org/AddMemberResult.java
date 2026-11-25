package org.dodds.nfrapi.org;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Optional;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AddMemberResult {
    public enum ResponseStatus {
        ADDED,
        INVITED
    }

    private ResponseStatus status;
    private OrgMemberDto member;
    private String email;

    Optional<OrgMemberDto> findOrgMemberDto() {
        return Optional.ofNullable(member);
    }
}
