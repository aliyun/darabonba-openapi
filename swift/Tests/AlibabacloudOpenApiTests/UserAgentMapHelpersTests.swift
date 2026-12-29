import XCTest
import AlibabacloudGatewaySPI
@testable import AlibabacloudOpenApi

final class UserAgentMapHelpersTests: XCTestCase {
    func testCopyAttributeMapPreservesNilAndEmptyMaps() {
        let missing = AlibabacloudGatewaySPI.AttributeMap([:])
        missing.key = nil
        missing.attributes = nil
        let missingCopy = Utils.copyAttributeMap(missing)
        XCTAssertNil(missingCopy.key)
        XCTAssertNil(missingCopy.attributes)

        let empty = AlibabacloudGatewaySPI.AttributeMap([:])
        empty.key = [:]
        empty.attributes = [:]
        let emptyCopy = Utils.copyAttributeMap(empty)
        XCTAssertNotNil(emptyCopy.key)
        XCTAssertEqual(emptyCopy.key?.count, 0)
        XCTAssertNotNil(emptyCopy.attributes)
        XCTAssertEqual(emptyCopy.attributes?.count, 0)

        let source = AlibabacloudGatewaySPI.AttributeMap([:])
        source.key = ["value": "original"]
        source.attributes = ["value": "original"]
        let copied = Utils.copyAttributeMap(source)
        copied.key?["value"] = "changed"
        copied.key?["added"] = "new"
        copied.attributes?["value"] = "changed"
        XCTAssertEqual(source.key?["value"], "original")
        XCTAssertNil(source.key?["added"])
        XCTAssertEqual(source.attributes?["value"] as? String, "original")
    }

    func testMergeAttributeMapMergesChangesExceptEndpointSource() {
        let source = AlibabacloudGatewaySPI.AttributeMap([:])
        source.key = [
            "endpointSource": "l", "modified": "old",
            "deleted": "remove", "unchanged": "same",
        ]
        source.attributes = ["modified": "old", "deleted": "remove", "unchanged": "same"]
        let before = Utils.copyAttributeMap(source)
        let request = Utils.copyAttributeMap(source)
        request.key?["endpointSource"] = "p"
        request.key?["modified"] = "new"
        request.key?["added"] = "added"
        request.key?.removeValue(forKey: "deleted")
        request.attributes?["modified"] = "new"
        request.attributes?["added"] = "added"
        request.attributes?.removeValue(forKey: "deleted")

        Utils.mergeAttributeMap(source, before, request)
        XCTAssertEqual(source.key?["endpointSource"], "l")
        XCTAssertEqual(source.key?["modified"], "new")
        XCTAssertEqual(source.key?["added"], "added")
        XCTAssertNil(source.key?["deleted"])
        XCTAssertEqual(source.key?["unchanged"], "same")
        XCTAssertEqual(source.attributes?["modified"] as? String, "new")
        XCTAssertEqual(source.attributes?["added"] as? String, "added")
        XCTAssertNil(source.attributes?["deleted"])
        XCTAssertEqual(source.attributes?["unchanged"] as? String, "same")
    }
}
