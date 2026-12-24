package kr.kkori.rpg.book;

import kr.kkori.rpg.party.Parties;

/** 마법 책의 메뉴에서 쓰는 기능들 */
public record BookTools(WorldMap map, Whispers whispers, WhisperDialog dialog, Teleports teleports, Quiet quiet,
                        Parties parties) {
}
