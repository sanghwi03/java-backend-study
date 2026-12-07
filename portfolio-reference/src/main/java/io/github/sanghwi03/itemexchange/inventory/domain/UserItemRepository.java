package io.github.sanghwi03.itemexchange.inventory.domain;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserItemRepository extends JpaRepository<UserItem, Long> {

    /** fetch join: 인벤토리 + 아이템 이름을 쿼리 1번으로 가져온다. (N+1 문제 방지) */
    @Query("""
            select ui from UserItem ui
              join fetch ui.item
             where ui.user.id = :userId and ui.quantity > 0
             order by ui.item.id
            """)
    List<UserItem> findAllWithItemByUserId(@Param("userId") Long userId);

    boolean existsByUser_IdAndItem_Id(Long userId, Long itemId);

    /**
     * 수량이 충분할 때만 뺀다. 동시에 두 번 등록해도 가진 것보다 많이 팔 수 없다.
     * @return 1이면 성공, 0이면 수량 부족
     */
    @Modifying(flushAutomatically = true)
    @Query("""
            update UserItem ui
               set ui.quantity = ui.quantity - :quantity, ui.updatedAt = :now
             where ui.user.id = :userId and ui.item.id = :itemId and ui.quantity >= :quantity
            """)
    int decreaseIfEnough(@Param("userId") Long userId, @Param("itemId") Long itemId,
                         @Param("quantity") int quantity, @Param("now") LocalDateTime now);

    /** @return 1이면 성공, 0이면 인벤토리 칸이 아직 없음 */
    @Modifying(flushAutomatically = true)
    @Query("""
            update UserItem ui
               set ui.quantity = ui.quantity + :quantity, ui.updatedAt = :now
             where ui.user.id = :userId and ui.item.id = :itemId
            """)
    int increase(@Param("userId") Long userId, @Param("itemId") Long itemId,
                 @Param("quantity") int quantity, @Param("now") LocalDateTime now);
}
