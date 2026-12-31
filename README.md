# Кут заточки / Knife Angle

[English below](#english)

Телефон замість кутоміра для точилок, на яких немає поділок. Ставиш його ребром на площадку, обнуляєш, переставляєш на стрижень і бачиш кут заточки. Коли кут збігся з потрібним, телефон подає звук і вібрацію.

**[Завантажити APK](https://github.com/vlgook/knife-angle/releases/latest/download/Knife-Angle.apk)** · Android 8.0+ · [усі версії](https://github.com/vlgook/knife-angle/releases)

![Кут збігся з ціллю](docs/target.png)

## Для яких точилок

| Підходить | З умовою | Не підходить |
|---|---|---|
| Камінь на стрижні, ніж нерухомо лежить на площадці: Edge Pro Apex, Ruixin Pro та їхні копії | Поворотний затискач: Hapstone, TSPROF. Потрібне рівне місце, паралельне лезу, куди стане телефон | Роликові (Horl), протяжні, електричні, заточка на камені з руки |

## Як міряти

![Схема точилки в довідці застосунку](docs/help.png)

1. **Обнули.** Зніми ніж. Постав телефон довгим ребром без кнопок на площадку, вздовж нахилу від стійки до краю, і натисни «Обнулити на площадці».
2. **Виміряй.** Закріпи ніж, опусти камінь на лезо. Постав те саме ребро на стрижень, екраном у той самий бік. Стрижень має йти до леза під прямим кутом.
3. **Виставляй.** Рухай напрямну по стійці, доки не почуєш сигнал. Він лунає в межах ±0,5° від цілі.

Поставив камінь іншої товщини або зсунув точилку – повтори все з першого кроку.

## Ножі

У списку стоїть повний кут леза. Застосунок міряє одну сторону, тобто половину.

| Ніж | Повний кут | На сторону |
|---|---|---|
| Філейний, для м'яких продуктів | 15° | 7,5° |
| Японський кухонний | 20° | 10° |
| Шеф-ніж (європейський) | 25° | 12,5° |
| EDC / кишеньковий | 30° | 15° |
| Туристичний, мисливський | 35° | 17,5° |
| Тактичний | 40° | 20° |
| Для замороженого | 40° | 20° |
| Для дерева, шкіри | 50° | 25° |

Для замороженого взято середину діапазону 35–45°: такий ніж витримує ударні навантаження.

Якщо виробник вказав інший кут, бери його. До списку можна додати до п'яти своїх ножів, від 15° до 80°.

![Список ножів](docs/knives.png)

## Заводський кут

Зафарбуй маркером фаску і проведи каменем кілька разів. Фарба стерлася лише далі від кромки: підніми стрижень. Лише біля кромки: опусти. Стерлася по всій ширині: натисни «Зафіксувати», потім «Зберегти як ніж».

## Порівняння двох сторін

Зафіксуй першу сторону, натисни «Це сторона 1», переверни ніж і зафіксуй другу. Застосунок покаже різницю, повний кут і на скільки посунути стрижень.

![Порівняння сторін](docs/sides.png)

## Як рахує

Кут на сторону = |нахил стрижня − нахил площадки|. Постійна похибка акселерометра входить в обидва виміри й майже повністю віднімається. Повний кут: сума двох сторін, а доки виміряно одну, вона подвоюється. Якщо лезо звужується клином від самого обуха, справжній повний кут менший на кут цього клина.

Точність залежить від датчика телефона. Перевір її на косинці з відомим кутом.

## Дозволи

- **Інтернет і встановлення застосунків:** лише для оновлень. Під час запуску застосунок дізнається номер останнього релізу на GitHub і, якщо є новіший, пропонує поставити.
- **Вібрація:** для сигналу.

Застосунок нічого не збирає і не надсилає. Свої ножі зберігаються в телефоні; якщо ввімкнено резервне копіювання Android, вони потрапляють і в нього.

## English

Turns an Android phone into an angle gauge for guided-rod knife sharpeners that have no scale. The interface is in Ukrainian and English.

**[Download the APK](https://github.com/vlgook/knife-angle/releases/latest/download/Knife-Angle.apk)** · Android 8.0+

**Works with** a stone on a rod and a knife resting on a table: Edge Pro Apex, Ruixin Pro and their copies. Rotating clamps (Hapstone, TSPROF) work if there is a flat spot parallel to the blade. It does not suit rolling, pull-through or electric sharpeners, or freehand sharpening.

1. Take the knife off. Stand the phone on its long edge without buttons on the table, along the slope, and tap **Set zero on the table**.
2. Fix the knife, rest the stone on the edge and stand the same phone edge on the rod, screen facing the same way. Keep the rod square to the blade.
3. Move the guide along the post until the phone beeps and vibrates: you are within ±0.5° of the target.

| Knife | Inclusive angle | Per side |
|---|---|---|
| Fillet, soft food | 15° | 7.5° |
| Japanese kitchen | 20° | 10° |
| Chef's knife (Western) | 25° | 12.5° |
| EDC / pocket | 30° | 15° |
| Outdoor, hunting | 35° | 17.5° |
| Tactical | 40° | 20° |
| Frozen food | 40° | 20° |
| Wood and leather | 50° | 25° |

Your own knives can have any inclusive angle from 15° to 80°.

**Capture** stores the measured angle. Save it as one of up to five knives of your own, or compare both sides of the blade. The in-app help explains how to find the factory angle with a marker.

The angle per side is the difference between the rod and table tilt, so a constant sensor error mostly cancels out. The internet is used only to check GitHub for a newer version. Nothing is collected.

---

Автор / Author: [Володимир Гук](https://www.linkedin.com/in/vladimirguk/)  
Ліцензія / License: [MIT](LICENSE)
