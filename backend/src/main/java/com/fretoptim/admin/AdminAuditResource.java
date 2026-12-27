package com.fretoptim.admin;

import com.fretoptim.audit.AuditDto;
import com.fretoptim.audit.JournalAuditService;
import com.fretoptim.common.PageDto;
import com.fretoptim.compte.Role;
import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;

/** GET /api/admin/audit : journal des opérations sensibles, du plus récent au plus ancien. */
@Path("/admin/audit")
@RequestScoped
@RolesAllowed(Role.N_ADMIN)
@Produces(MediaType.APPLICATION_JSON)
public class AdminAuditResource {

    @Inject
    JournalAuditService service;

    @GET
    public PageDto<AuditDto> lister(@QueryParam("page") @DefaultValue("0") int page,
                                    @QueryParam("size") @DefaultValue("20") int size) {
        return service.lister(page, size);
    }
}
