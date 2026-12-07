# Day 1 미니 미션 — 아이템 목록 정렬 & 검색

**목표**: AI 없이 직접 손으로 코드를 쳐 보면서 Java 기본 문법(`List`, `Comparator` / `Stream`, `Optional` 또는 반복문)을 감으로 익히기

> 정답 코드를 검색하거나 AI에게 물어보지 않고, 막히면 아래 **힌트**만 보고 최소 30분은 스스로 붙잡아 봅니다.
> (설계가 막히면 타네에게 "이 구조로 가려는데 어때?" 하고 물어보는 건 괜찮습니다. 코드를 대신 써 달라는 것만 참기.)

---

## 📁 만들 파일

```
week01/
├── MISSION_01.md   ← 이 문서
└── src/
    ├── Item.java
    └── Main.java
```

---

## 1️⃣ 요구사항 — `src/Item.java`

아이템 하나를 나타내는 클래스를 만듭니다.

- **필드**
  - `String name` — 아이템 이름
  - `int price` — 가격
- **생성자**: 이름과 가격을 받아 초기화
- **getter**: `getName()`, `getPrice()`
- (선택) `toString()`을 오버라이드해서 `롱소드 (3200)`처럼 예쁘게 출력되게 해 보기

## 2️⃣ 요구사항 — `src/Main.java`

`main` 메서드 안에서:

1. 아이템 **3개 이상**을 `List<Item>`에 담기 (예: 포션, 롱소드, 엘릭서 …)
2. **가격이 비싼 순**으로 정렬해서 전부 출력하기
3. 특정 아이템 이름으로 **검색**하기
   - 있으면 → 그 아이템의 **가격 출력**
   - 없으면 → **`"없는 아이템입니다"` 출력**

정렬은 `Comparator`를 직접 쓰거나 `Stream`으로, 검색은 `Optional`을 쓰거나 `for` 반복문으로 — **둘 다 해 보고** 편한 쪽을 골라도 좋습니다.

---

## ✅ 출력 예시

> 아이템 이름·가격은 예시일 뿐입니다. 본인 아이템으로 채워도 됩니다.

```
[가격 높은 순]
엘릭서 - 5000
롱소드 - 3200
포션 - 500

[검색] 롱소드
롱소드의 가격은 3200원입니다.

[검색] 방패
없는 아이템입니다
```

*(검색은 `"롱소드"`처럼 코드에 직접 넣어 둔 문자열로 해도 되고, `Scanner`로 입력받아도 됩니다. 입력은 선택.)*

---

## 💡 힌트 (C# 경험을 디딤돌로)

| 하고 싶은 일 | C#에서 | Java에서 |
| :--- | :--- | :--- |
| 가격 기준 내림차순 정렬 | `list.OrderByDescending(x => x.Price)` | `Comparator.comparingInt(Item::getPrice).reversed()` + `list.sort(...)` |
| 조건에 맞는 하나 찾기 | `list.FirstOrDefault(x => x.Name == s)` | `stream().filter(...).findFirst()` → `Optional` |
| 없을 때 기본값 | `?? fallback` | `orElse` / `orElseGet` / `orElseThrow` |
| "값이 있을 수도 있음" 표현 | `int?`, `Nullable<T>` | `Optional<Item>` |

- `Optional`의 `ifPresentOrElse`를 쓰면 "있으면 가격, 없으면 메시지"를 한 흐름으로 처리할 수 있습니다.
- 문자열 비교는 `==`가 아니라 `equals` — C#과 같은 함정이지만 Java에서 특히 자주 틀립니다.
- 정렬에서 `Comparator`는 **"두 객체를 어떻게 비교할지"만 정하는 도구**라고 생각하면 됩니다. (C#의 `IComparer<T>`와 같은 역할)

---

## 🛠 실행 팁

터미널에서:

```bash
cd week01
javac -d out/ src/Item.java src/Main.java
java -cp out Main
```

- IntelliJ에서는 `week01/src`를 소스 루트로 열고 `Main`을 실행하면 됩니다.
- `out/`, `*.class`는 `.gitignore`에 걸려 있어서 커밋되지 않습니다. 확인 후 `git status`로 한 번 더 보기.

---

## 🏁 완료 기준

- [ ] `Item.java`, `Main.java` 작성 완료
- [ ] **실행해서** 정렬 결과와 검색 결과 확인
- [ ] GitHub에 **커밋 & 푸시**
- [ ] 타네에게 **"올렸어"** 한마디 → 코드 리뷰 진행

---

## 🔜 그다음

커밋을 올리고 알려주면 함께 볼 것:

- `Comparator` 정렬 vs `Stream` 정렬 — 어느 쪽이 더 읽기 좋았는지
- `Optional`을 쓸 때 피해야 할 안티패턴 (`get()` 남용, 필드로 들고 다니기 등)
- 면접 꼬리질문 1~2개
