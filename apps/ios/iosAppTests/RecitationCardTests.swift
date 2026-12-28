import Foundation
import Testing

/// After an update the player widget still has the card the version before it wrote, until something is recited.
struct RecitationCardTests {
    /// As version 1.5.0 wrote it.
    private func card(surah: Int, ayah: Int, of count: Int, shuffled: Bool) throws -> RecitationCard {
        let json = """
        {"surah":\(surah),"ayah":\(ayah),"ayahCount":\(count),"surahName":"","reciter":"","playing":false,\
        "failed":false,"shuffled":\(shuffled),"written":0}
        """
        return try JSONDecoder().decode(RecitationCard.self, from: Data(json.utf8))
    }

    @Test("A card of the version before keeps its progress and its steps")
    func earlierCard() throws {
        let last = try card(surah: 114, ayah: 4, of: 6, shuffled: false)
        #expect(last.progress == 0.6)
        #expect(last.hasPrevious && !last.hasNext)
        let first = try card(surah: 1, ayah: 1, of: 7, shuffled: false)
        #expect(first.progress == 0)
        #expect(!first.hasPrevious && first.hasNext)
        let drawn = try card(surah: 1, ayah: 7, of: 7, shuffled: true)
        #expect(drawn.progress == 1)
        #expect(drawn.hasPrevious && drawn.hasNext)
    }
}
