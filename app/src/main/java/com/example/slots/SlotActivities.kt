package com.example.slots

class Slot1Activity : BaseSlotActivity(1)
class Slot2Activity : BaseSlotActivity(2)
class Slot3Activity : BaseSlotActivity(3)
class Slot4Activity : BaseSlotActivity(4)
class Slot5Activity : BaseSlotActivity(5)
class Slot6Activity : BaseSlotActivity(6)
class Slot7Activity : BaseSlotActivity(7)
class Slot8Activity : BaseSlotActivity(8)
class Slot9Activity : BaseSlotActivity(9)
class Slot10Activity : BaseSlotActivity(10)

fun slotActivityClass(slot: Int): Class<out BaseSlotActivity> = when (slot) {
    1 -> Slot1Activity::class.java
    2 -> Slot2Activity::class.java
    3 -> Slot3Activity::class.java
    4 -> Slot4Activity::class.java
    5 -> Slot5Activity::class.java
    6 -> Slot6Activity::class.java
    7 -> Slot7Activity::class.java
    8 -> Slot8Activity::class.java
    9 -> Slot9Activity::class.java
    else -> Slot10Activity::class.java
}
