package fr.coloc.api.common.persistence;

import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

/**
 * Entité dont l'identifiant est attribué par l'application (UUID généré en Java, ou identifiant repris des
 * données existantes) et non par la base.
 * <p>
 * Sans cela, Spring Data considérerait toute entité ayant un identifiant comme existante et ferait un
 * {@code SELECT} + {@code merge} au lieu d'un simple {@code INSERT}.
 */
@MappedSuperclass
public abstract class AssignedIdEntity<ID> implements Persistable<ID> {

    @Transient
    private boolean isNew = true;

    @Override
    public boolean isNew() {
        return isNew;
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        this.isNew = false;
    }
}
