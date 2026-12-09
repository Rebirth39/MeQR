import XCTest

final class LayoutTests: XCTestCase {
    func testChineseInkAndRequestIcon() {
        let app = XCUIApplication(); app.launchArguments = ["chinese"]; app.launch()
        XCTAssertTrue(app.staticTexts["tag-label-世界计划"].waitForExistence(timeout: 5))
        capture("chinese-solid-ink")
        app.buttons["Library"].tap()
        let request = app.buttons["申请收录 Tag"]
        XCTAssertTrue(request.waitForExistence(timeout: 5))
        XCTAssertTrue(request.isHittable)
        capture("request-icon-visible")
        request.tap()
        XCTAssertTrue(app.textFields["所属作品 / IP"].waitForExistence(timeout: 3))
    }
    func testLargePalette() {
        let app = XCUIApplication(); app.launchArguments = ["palette", "narrow", "large"]; app.launch()
        app.buttons["Tag Colors"].tap()
        app.swipeUp()
        let field = app.textFields["tag-hex-0"].firstMatch
        XCTAssertTrue(field.waitForExistence(timeout: 3))
        let handle = app.images["tag-color-handle-Project Sekai-0"]
        XCTAssertGreaterThanOrEqual(field.frame.width, 78)
        XCTAssertLessThanOrEqual(handle.frame.maxX, field.frame.minX)
        XCTAssertLessThanOrEqual(field.frame.maxX, 361)
        capture("custom-large-narrow")
    }
    func testDragAndCopy() {
        let app = XCUIApplication(); app.launchArguments = ["palette", "narrow"]; app.launch()
        app.buttons["Tag Colors"].tap()
        app.swipeUp()
        let first = app.images["tag-color-handle-Project Sekai-0"]
        let second = app.images["tag-color-handle-Project Sekai-1"]
        XCTAssertTrue(first.waitForExistence(timeout: 3))
        first.press(forDuration: 1, thenDragTo: second)
        capture("custom-five-drag")
        app.buttons["Copy Colors To…"].firstMatch.tap()
        app.buttons["Hatsune Miku"].firstMatch.tap()
        app.swipeUp()
        app.swipeUp()
        XCTAssertEqual(app.staticTexts["stored-palette"].label, "#ABCDEF,#123456,#FF9900,#EE1166,#FFFFFF")
        XCTAssertEqual(app.staticTexts["copied-palette"].label, app.staticTexts["stored-palette"].label)
        capture("copied-five")
    }
    func testDragPairCancelAndChangeKind() {
        let app = XCUIApplication(); app.launchArguments = ["chinese", "pairs"]; app.launch()
        let first = app.staticTexts["tag-label-星乃一歌"]
        let second = app.staticTexts["tag-label-天马咲希"]
        XCTAssertTrue(first.waitForExistence(timeout: 6))
        first.press(forDuration: 0.8, thenDragTo: second)
        XCTAssertTrue(app.alerts.firstMatch.waitForExistence(timeout: 4))
        app.alerts.buttons["取消"].tap()
        XCTAssertTrue(first.exists); XCTAssertTrue(second.exists)
        first.press(forDuration: 0.8, thenDragTo: second)
        XCTAssertTrue(app.alerts.firstMatch.waitForExistence(timeout: 4))
        app.alerts.buttons["CB"].tap()
        let combined = app.staticTexts["tag-label-一歌&咲希"]
        XCTAssertTrue(combined.waitForExistence(timeout: 4))
        XCTAssertFalse(first.exists); XCTAssertFalse(second.exists)
        capture("cb-pair-editor")
        app.buttons["标签颜色"].tap()
        let picker = app.segmentedControls["tag-pair-kind-一歌&咲希"]
        XCTAssertTrue(picker.waitForExistence(timeout: 4))
        picker.buttons["CP"].tap()
        XCTAssertTrue(combined.label.contains("CP"))
        capture("cp-pair-editor")
        app.swipeUp(); app.swipeUp()
        app.buttons["Reopen Stored Tags"].tap()
        let stored = app.staticTexts["pair-state"]
        XCTAssertTrue(stored.label.contains("一歌&咲希"))
        XCTAssertEqual(stored.label.components(separatedBy: "\n").count, 3)
        app.swipeDown(); app.swipeDown()
        XCTAssertTrue(combined.waitForExistence(timeout: 4))
        XCTAssertTrue(combined.label.contains("CP"))
        capture("pair-reopened")
    }
    func testReverseDragAndSwapSides() {
        let app = XCUIApplication(); app.launchArguments = ["chinese", "pairs"]; app.launch()
        let ichika = app.staticTexts["tag-label-星乃一歌"]
        let saki = app.staticTexts["tag-label-天马咲希"]
        XCTAssertTrue(saki.waitForExistence(timeout: 6))
        saki.press(forDuration: 0.8, thenDragTo: ichika)
        XCTAssertTrue(app.alerts.firstMatch.waitForExistence(timeout: 4))
        app.alerts.buttons["CP"].tap()
        let reverse = app.staticTexts["tag-label-咲希&一歌"]
        XCTAssertTrue(reverse.waitForExistence(timeout: 4))
        XCTAssertTrue(reverse.label.contains("CP"))
        app.buttons["标签颜色"].tap()
        XCTAssertFalse(app.segmentedControls["tag-appearance-咲希&一歌"].exists)
        let swap = app.buttons["tag-pair-swap-咲希&一歌"]
        XCTAssertTrue(swap.waitForExistence(timeout: 4))
        let bold = app.buttons["tag-weight-咲希&一歌"]
        XCTAssertGreaterThan(swap.frame.midX, bold.frame.midX)
        bold.tap()
        let weight = bold.value as? String
        capture("reverse-pair-controls")
        swap.tap()
        let forward = app.staticTexts["tag-label-一歌&咲希"]
        XCTAssertTrue(forward.waitForExistence(timeout: 4))
        XCTAssertTrue(forward.label.contains("CP"))
        XCTAssertEqual(app.buttons["tag-weight-一歌&咲希"].value as? String, weight)
        let picker = app.segmentedControls["tag-pair-kind-一歌&咲希"]
        picker.buttons["CB"].tap()
        app.buttons["tag-pair-swap-一歌&咲希"].tap()
        XCTAssertTrue(reverse.waitForExistence(timeout: 4))
        XCTAssertTrue(reverse.label.contains("CB"))
        XCTAssertFalse(app.segmentedControls["tag-appearance-咲希&一歌"].exists)
        capture("swapped-cb-pair")
        app.swipeUp(); app.swipeUp()
        app.buttons["Reopen Stored Tags"].tap()
        XCTAssertTrue(app.staticTexts["pair-state"].label.contains("咲希&一歌"))
        app.swipeDown(); app.swipeDown()
        XCTAssertTrue(reverse.waitForExistence(timeout: 4))
        XCTAssertTrue(reverse.label.contains("CB"))
        capture("swapped-pair-reopened")
    }
    func testOrdinaryWhiteStyleAndReopen() {
        let app = XCUIApplication(); app.launchArguments = ["chinese", "white"]; app.launch()
        XCTAssertTrue(app.staticTexts["tag-label-星乃一歌"].waitForExistence(timeout: 6))
        app.buttons["标签颜色"].tap()
        for tag in ["星乃一歌", "世界计划", "Pure White"] {
            let appearance = app.segmentedControls["tag-appearance-" + tag]
            for _ in 0..<6 { if appearance.isHittable { break }; app.swipeUp() }
            XCTAssertTrue(appearance.waitForExistence(timeout: 3))
            appearance.buttons["白底"].tap()
            XCTAssertTrue(appearance.buttons["白底"].isSelected)
        }
        capture("white-ordinary-custom")
        app.swipeUp(); app.swipeUp()
        app.buttons["Reopen Stored Tags"].tap()
        let state = app.staticTexts["appearance-state"]
        XCTAssertTrue(state.label.contains("星乃一歌:white:2"))
        XCTAssertTrue(state.label.contains("世界计划:white:6"))
        XCTAssertTrue(state.label.contains("Pure White:white:1"))
        for _ in 0..<6 { if app.segmentedControls["tag-appearance-星乃一歌"].isHittable { break }; app.swipeDown() }
        capture("white-ordinary-reopened")
        let appearance = app.segmentedControls["tag-appearance-星乃一歌"]
        appearance.buttons["实心"].tap()
        XCTAssertTrue(appearance.buttons["实心"].isSelected)
        app.swipeUp(); app.swipeUp(); app.swipeUp()
        XCTAssertTrue(state.label.contains("星乃一歌:filled:2"))
        XCTAssertTrue(state.label.contains("世界计划:white:6"))
    }
    func testDreamTagInputAndRelationship() {
        let app = XCUIApplication(); app.launchArguments = ["chinese", "dream"]; app.launch()
        let character = app.staticTexts["tag-label-高松灯"]
        XCTAssertTrue(character.waitForExistence(timeout: 6))
        let field = app.textFields.firstMatch
        field.tap()
        field.typeText("heilhitler\n")
        XCTAssertTrue(app.alerts.firstMatch.waitForExistence(timeout: 4))
        app.alerts.buttons.firstMatch.tap()
        XCTAssertFalse(app.staticTexts["tag-label-heilhitler"].exists)
        field.tap()
        field.typeText("My CN\n")
        let cn = app.staticTexts["tag-label-My CN"]
        XCTAssertTrue(cn.waitForExistence(timeout: 4))
        cn.press(forDuration: 0.8, thenDragTo: character, withVelocity: .slow, thenHoldForDuration: 0.4)
        let alert = app.alerts["请问您和角色的关系是？"]
        XCTAssertTrue(alert.waitForExistence(timeout: 4))
        XCTAssertTrue(alert.buttons["爱情向"].exists)
        alert.buttons["友情·亲情向"].tap()
        let combined = app.staticTexts["tag-label-My CN&高松灯"]
        XCTAssertTrue(combined.waitForExistence(timeout: 4))
        XCTAssertTrue(combined.label.contains("友情·亲情向"))
    }

    func testDreamTagColorAndSplit() {
        let app = XCUIApplication(); app.launchArguments = ["chinese", "dream"]; app.launch()
        let character = app.staticTexts["tag-label-高松灯"]
        XCTAssertTrue(character.waitForExistence(timeout: 6))
        let input = app.textFields.firstMatch
        input.tap(); input.typeText("My CN\n")
        let cn = app.staticTexts["tag-label-My CN"]
        XCTAssertTrue(cn.waitForExistence(timeout: 4))
        cn.press(forDuration: 0.8, thenDragTo: character, withVelocity: .slow, thenHoldForDuration: 0.4)
        let relation = app.alerts["请问您和角色的关系是？"]
        XCTAssertTrue(relation.waitForExistence(timeout: 4))
        relation.buttons["友情·亲情向"].tap()
        app.buttons["标签颜色"].tap()
        let hex = app.textFields["tag-dream-cn-hex-My CN&高松灯"]
        XCTAssertTrue(hex.waitForExistence(timeout: 4))
        if !hex.isHittable { app.swipeUp() }
        hex.coordinate(withNormalizedOffset: CGVector(dx: 0.97, dy: 0.5)).tap()
        hex.typeText(String(repeating: XCUIKeyboardKey.delete.rawValue, count: 7) + "#F0F7FB")
        XCTAssertEqual(hex.value as? String, "#F0F7FB")
        let add = app.buttons["tag-dream-add-character-My CN&高松灯"]
        if !add.isHittable { app.swipeUp() }
        add.tap()
        XCTAssertFalse(add.isEnabled)
        XCTAssertTrue(app.buttons["tag-weight-高松灯"].waitForExistence(timeout: 4))
        let split = app.buttons["tag-pair-split-My CN&高松灯"]
        if !split.isHittable { app.swipeUp() }
        split.tap()
        XCTAssertTrue(app.buttons["tag-weight-My CN"].waitForExistence(timeout: 4))
        XCTAssertFalse(app.buttons["tag-pair-split-My CN&高松灯"].exists)
        XCTAssertTrue(app.textFields.matching(NSPredicate(format: "value == %@", "#F0F7FB")).firstMatch.exists)
    }

    func testPairableTagsReorderAtEdge() {
        let app = XCUIApplication(); app.launchArguments = ["chinese", "pairs"]; app.launch()
        let source = app.staticTexts["tag-label-星乃一歌"]
        let target = app.collectionViews["selected-tags"].cells["tag-chip-天马咲希"]
        XCTAssertTrue(source.waitForExistence(timeout: 6))
        XCTAssertTrue(target.exists)
        let rightEdge = target.coordinate(withNormalizedOffset: CGVector(dx: 0.99, dy: 0.5))
        source.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5))
            .press(forDuration: 0.8, thenDragTo: rightEdge, withVelocity: .slow, thenHoldForDuration: 0.3)
        XCTAssertFalse(app.alerts.firstMatch.exists)
        XCTAssertEqual(app.staticTexts["pair-state"].label.components(separatedBy: "\n").prefix(2),
                       ["天马咲希", "星乃一歌"].prefix(2))
    }

    func testOtherIPStaysSeparate() {
        let app = XCUIApplication(); app.launchArguments = ["chinese", "pairs"]; app.launch()
        let first = app.staticTexts["tag-label-星乃一歌"]
        let other = app.staticTexts["tag-label-高松灯"]
        XCTAssertTrue(first.waitForExistence(timeout: 6))
        first.press(forDuration: 0.8, thenDragTo: other)
        XCTAssertFalse(app.alerts.firstMatch.exists)
        XCTAssertTrue(first.exists); XCTAssertTrue(other.exists)
        XCTAssertNotEqual(app.staticTexts["pair-state"].label.components(separatedBy: "\n").first, "星乃一歌")
        capture("other-ip-reorder")
    }





    private func capture(_ name: String) {
        let attachment = XCTAttachment(screenshot: XCUIScreen.main.screenshot()); attachment.name = name; attachment.lifetime = .keepAlways; add(attachment)
        let directory = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
        try? XCUIScreen.main.screenshot().pngRepresentation.write(to: directory.appendingPathComponent(name + ".png"))
        try? XCUIApplication().debugDescription.write(to: directory.appendingPathComponent(name + ".txt"), atomically: true, encoding: .utf8)
    }
    func testIncompleteHexKeepsColorRowsInPlace() {
        let app = XCUIApplication(); app.launchArguments = ["hex-edit", "narrow"]; app.launch()
        app.buttons["Tag Colors"].tap()
        let first = app.textFields["tag-hex-0"]
        let second = app.textFields["tag-hex-1"]
        let firstHandle = app.images["tag-color-handle-My Custom Tag-0"]
        let secondHandle = app.images["tag-color-handle-My Custom Tag-1"]
        XCTAssertTrue(first.waitForExistence(timeout: 4))
        first.coordinate(withNormalizedOffset: CGVector(dx: 0.95, dy: 0.5)).tap()
        first.typeText(" " + XCUIKeyboardKey.delete.rawValue)
        XCTAssertEqual(first.value as? String, "#123456")
        let rowSpacing = secondHandle.frame.midY - firstHandle.frame.midY
        first.typeText(XCUIKeyboardKey.delete.rawValue)
        XCTAssertEqual(first.value as? String, "#12345")
        XCTAssertEqual(secondHandle.frame.midY - firstHandle.frame.midY, rowSpacing, accuracy: 1)
        first.typeText("A")
        XCTAssertEqual(first.value as? String, "#12345A")
        XCTAssertEqual(second.value as? String, "#ABCDEF")
        XCTAssertEqual(secondHandle.frame.midY - firstHandle.frame.midY, rowSpacing, accuracy: 1)
    }

    func testSystemColorPickerKeepsExactHex() {
        let app = XCUIApplication(); app.launchArguments = ["hex-edit", "narrow"]; app.launch()
        app.buttons["Tag Colors"].tap()
        let inlineHex = app.textFields["tag-hex-0"]
        XCTAssertTrue(inlineHex.waitForExistence(timeout: 4))
        let swatch = app.descendants(matching: .any)["tag-color-picker-0"].firstMatch
        XCTAssertTrue(swatch.exists)
        swatch.tap()
        let sliders = app.buttons["Sliders"]
        XCTAssertTrue(sliders.waitForExistence(timeout: 4))
        sliders.tap()
        let pickerHex = app.textFields.matching(NSPredicate(format: "value == %@", "123456")).firstMatch
        XCTAssertTrue(pickerHex.waitForExistence(timeout: 4))
        pickerHex.coordinate(withNormalizedOffset: CGVector(dx: 0.98, dy: 0.5)).tap()
        pickerHex.typeText(String(repeating: XCUIKeyboardKey.delete.rawValue, count: 6) + "F0F7FB\n")
        XCTAssertTrue(app.textFields.matching(NSPredicate(format: "value == %@", "F0F7FB")).firstMatch.waitForExistence(timeout: 4))
        app.buttons["close"].firstMatch.tap()
        XCTAssertEqual(inlineHex.value as? String, "#F0F7FB")
    }

    func testCustomPaletteNarrow() {
        let app = XCUIApplication(); app.launchArguments = ["narrow"]; app.launch()
        XCTAssertTrue(app.staticTexts["Storage passed"].waitForExistence(timeout: 10))
        app.buttons["Tag Colors"].tap()
        let custom = app.buttons["Custom"].firstMatch
        XCTAssertTrue(custom.waitForExistence(timeout: 3)); custom.tap()
        let field = app.textFields["tag-hex-0"].firstMatch
        XCTAssertTrue(field.waitForExistence(timeout: 3))
        field.tap(); field.press(forDuration: 1)
        field.doubleTap()
        if app.menuItems["Select All"].exists { app.menuItems["Select All"].tap() }
        field.typeText(String(repeating: XCUIKeyboardKey.delete.rawValue, count: 12) + "#123456")
        app.swipeUp()
        capture("custom-narrow")
        XCTAssertTrue(app.staticTexts["stored-palette"].label.contains("#123456"))
    }
    func testSearchFavoritesAndRequest() {
        let app = XCUIApplication(); app.launch()
        app.buttons["Library"].tap()
        let search = app.searchFields.firstMatch
        XCTAssertTrue(search.waitForExistence(timeout: 5)); search.tap(); search.typeText("Saki")
        capture("ambiguous-search")
        XCTAssertTrue(app.staticTexts.containing(NSPredicate(format: "label CONTAINS %@", "Leo/need")).firstMatch.waitForExistence(timeout: 3))
        if app.buttons["Cancel"].exists { app.buttons["Cancel"].tap() }
        else if app.buttons["close"].exists { app.buttons["close"].tap() }
        app.buttons["Done"].tap()
        app.buttons["New Request"].tap()
        let work = app.textFields["Work / IP"]
        XCTAssertTrue(work.waitForExistence(timeout: 3)); work.tap(); work.typeText("Example IP")
        let description = app.textViews.firstMatch
        if description.exists { description.tap(); description.typeText("Please add this character") }
        else { let field = app.textFields["tag-report-description"]; field.tap(); field.typeText("Please add this character") }
        capture("native-request")
        app.buttons["Submit"].tap()
        XCTAssertTrue(app.staticTexts["tag-report-receipt"].waitForExistence(timeout: 3))
    }
}
