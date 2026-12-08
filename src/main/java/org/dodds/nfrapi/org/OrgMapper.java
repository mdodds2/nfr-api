package org.dodds.nfrapi.org;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface OrgMapper {

    @Mapping(target = "personal", source = "personal")
    OrgDto toDto(Organization organization);

    //Organization toEntity(CreateReportRequest request);
}
