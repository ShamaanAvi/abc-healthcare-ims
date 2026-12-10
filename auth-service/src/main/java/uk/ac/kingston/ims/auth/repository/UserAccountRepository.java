/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : auth-service
 *  File       : UserAccountRepository.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Spring Data repository for UserAccount (auth_db only; no
 *               other service reads this database).
 *  Design ref : TRD 7.3, CWK1 Fig. 2 (database per service)
 *  Traces to  : FR4, C-4
 * ============================================================================
 */
package uk.ac.kingston.ims.auth.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import uk.ac.kingston.ims.auth.domain.UserAccount;

import java.util.Optional;
import java.util.Set;

/** Repository pattern: persistence of {@link UserAccount}s. */
public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

    /**
     * @param username login name (exact match)
     * @return the account, if any
     */
    Optional<UserAccount> findByUsername(String username);

    /**
     * @param personId patient or staff ID
     * @return the account belonging to that person, if any
     */
    Optional<UserAccount> findByPersonId(Long personId);

    /**
     * @param username login name
     * @return {@code true} if the name is taken
     */
    boolean existsByUsername(String username);

    /**
     * @param personId patient or staff ID
     * @return {@code true} if that person already has a login
     */
    boolean existsByPersonId(Long personId);

    /**
     * IDs of every disabled login, for the revocation snapshot (ADR-P6).
     *
     * @return disabled user IDs (IDs only, no names)
     */
    @Query("select u.id from UserAccount u where u.enabled = false")
    Set<Long> findDisabledUserIds();
}
