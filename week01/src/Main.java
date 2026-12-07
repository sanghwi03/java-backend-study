import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class Main {
    public static void main(String[] args) {
        List<Item> items = new ArrayList<>();
        items.add(new Item("포션", 500));
        items.add(new Item("롱소드", 3200));
        items.add(new Item("엘릭서", 5000));

        // 가격 높은 순 정렬
        items.sort(Comparator.comparingInt(Item::getPrice).reversed());

        System.out.println("[가격 높은 순]");
        for (Item item : items) {
            System.out.println(item.getName() + " - " + item.getPrice());
        }

        search(items, "롱소드");
        search(items, "방패");
    }

    // main이 static이라, main에서 부르는 메서드도 static이어야 해 (C#도 같은 규칙)
    private static void search(List<Item> items, String keyword) {
        System.out.println();
        System.out.println("[검색] " + keyword);

        items.stream()
                .filter(item -> item.getName().equals(keyword))
                .findFirst()
                .ifPresentOrElse(
                        item -> System.out.println(item.getName() + "의 가격은 " + item.getPrice() + "원입니다."),
                        () -> System.out.println("없는 아이템입니다")
                );
    }
}