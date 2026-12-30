package tn.esprit.medibook.analytique;

import graphql.ErrorType;
import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import graphql.schema.DataFetchingEnvironment;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.BatchMapping;
import org.springframework.graphql.data.method.annotation.GraphQlExceptionHandler;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import tn.esprit.medibook.analytique.Indicateurs.*;

/** Résolveurs GraphQL : un champ du schéma non demandé par le client ne déclenche ni SQL ni appel réseau. */
@Controller
class TableauDeBordController {

    private final AnalytiqueService service;
    private final IndicateursRepository depot;
    private final AideDecision aide;

    TableauDeBordController(AnalytiqueService service, IndicateursRepository depot, AideDecision aide) {
        this.service = service;
        this.depot = depot;
        this.aide = aide;
    }

    @QueryMapping
    TableauDeBord tableauDeBord(@Argument LocalDate du, @Argument LocalDate au, @Argument Long medecinId) {
        return service.ouvrir(du, au, medecinId, estAdmin());
    }

    @MutationMapping
    @PreAuthorize("hasRole('ADMIN')")
    Reprise reprendreHistorique() {
        return service.reprendreHistorique();
    }

    @SchemaMapping
    Totaux totaux(TableauDeBord t) {
        return depot.totaux(t);
    }

    @SchemaMapping
    List<Jour> parJour(TableauDeBord t) {
        return service.parJour(t);
    }

    @SchemaMapping
    List<ActiviteMedecin> parMedecin(TableauDeBord t, @Argument int limite) {
        return depot.parMedecin(t, Math.max(1, Math.min(limite, 100)));
    }

    @SchemaMapping
    List<Affluence> affluence(TableauDeBord t) {
        return depot.affluence(t);
    }

    @SchemaMapping
    List<Recommandation> recommandations(TableauDeBord t) {
        return aide.recommander(t);
    }

    /** Appelé une seule fois avec toutes les lignes (DataLoader) : pas de problème « N + 1 » entre microservices. */
    @BatchMapping(typeName = "ActiviteMedecin")
    Map<ActiviteMedecin, Praticien> praticien(List<ActiviteMedecin> lignes) {
        var praticiens = service.praticiens(lignes.stream().map(ActiviteMedecin::medecinId).toList(), estAdmin());
        return lignes.stream().collect(Collectors.toMap(Function.identity(), l -> praticiens.get(l.medecinId())));
    }

    @BatchMapping(typeName = "Recommandation", field = "praticien")
    Map<Recommandation, Praticien> praticienConcerne(List<Recommandation> lignes) {
        var praticiens = service.praticiens(lignes.stream().map(Recommandation::medecinId).filter(Objects::nonNull).toList(), estAdmin());
        return lignes.stream().filter(l -> l.medecinId() != null)
                .collect(Collectors.toMap(Function.identity(), l -> praticiens.get(l.medecinId()), (a, b) -> a));
    }

    @GraphQlExceptionHandler
    GraphQLError interdit(AccessDeniedException e, DataFetchingEnvironment env) {
        return erreur(env, org.springframework.graphql.execution.ErrorType.FORBIDDEN,
                e.getMessage() == null || e.getMessage().equals("Access Denied") ? "Action réservée à un administrateur" : e.getMessage());
    }

    @GraphQlExceptionHandler
    GraphQLError invalide(IllegalArgumentException e, DataFetchingEnvironment env) {
        return erreur(env, ErrorType.ValidationError, e.getMessage());
    }

    @GraphQlExceptionHandler
    GraphQLError indisponible(AnalytiqueService.ServiceIndisponible e, DataFetchingEnvironment env) {
        return erreur(env, org.springframework.graphql.execution.ErrorType.INTERNAL_ERROR, e.getMessage());
    }

    private static GraphQLError erreur(DataFetchingEnvironment env, graphql.ErrorClassification type, String message) {
        return GraphqlErrorBuilder.newError(env).errorType(type).message("%s", message).build();
    }

    private static boolean estAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    }
}
