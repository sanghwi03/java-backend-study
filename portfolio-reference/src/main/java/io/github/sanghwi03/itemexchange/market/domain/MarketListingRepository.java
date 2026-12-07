package io.github.sanghwi03.itemexchange.market.domain;

import io.github.sanghwi03.itemexchange.market.api.dto.ListingResponse;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MarketListingRepository extends JpaRepository<MarketListing, Long> {

    /**
     * 비관적 락: SELECT ... FOR UPDATE.
     * 이 트랜잭션이 끝날 때까지 다른 트랜잭션은 같은 행을 FOR UPDATE로 읽거나 수정하지 못하고 기다린다.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from MarketListing l where l.id = :id")
    Optional<MarketListing> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            select new io.github.sanghwi03.itemexchange.market.domain.ListingSnapshot(l.id, l.item.id, l.seller.id, l.status)
              from MarketListing l
             where l.id = :id
            """)
    Optional<ListingSnapshot> findSnapshotById(@Param("id") Long id);

    @Query("""
            select l from MarketListing l
              join fetch l.item
              join fetch l.seller
             where l.id = :id
            """)
    Optional<MarketListing> findDetailById(@Param("id") Long id);

    /**
     * 거래소 검색. 필요한 컬럼만 DTO로 바로 받는다(프로젝션).
     * - keyword는 "앞부분 일치"(LIKE '롱%')만 지원 → items.name 인덱스를 탈 수 있다. ('%롱%'는 인덱스를 못 탄다)
     * - 정렬은 Pageable의 Sort로 붙는다. (ListingSort enum에서 허용한 것만)
     */
    @Query(value = """
            select new io.github.sanghwi03.itemexchange.market.api.dto.ListingResponse(
                       l.id, i.id, i.name, i.grade, l.quantity, l.price, l.price * l.quantity,
                       l.status, s.id, s.nickname, l.createdAt)
              from MarketListing l
              join l.item i
              join l.seller s
             where l.status = :status
               and (:itemId is null or i.id = :itemId)
               and (:sellerId is null or s.id = :sellerId)
               and (:keyword is null or i.name like concat(:keyword, '%'))
            """,
            countQuery = """
            select count(l)
              from MarketListing l
              join l.item i
              join l.seller s
             where l.status = :status
               and (:itemId is null or i.id = :itemId)
               and (:sellerId is null or s.id = :sellerId)
               and (:keyword is null or i.name like concat(:keyword, '%'))
            """)
    Page<ListingResponse> search(@Param("status") ListingStatus status,
                                 @Param("itemId") Long itemId,
                                 @Param("sellerId") Long sellerId,
                                 @Param("keyword") String keyword,
                                 Pageable pageable);
}
