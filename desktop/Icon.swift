// Draws the app icon (the 话 seal on navy) as a 1024 × 1024 PNG. Usage: Icon <output.png>
import Cocoa

let size = 1024.0
let image = NSImage(size: NSSize(width: size, height: size), flipped: false) { _ in
    // macOS icon grid: a rounded square inset from the canvas
    let tile = NSRect(x: 100, y: 100, width: 824, height: 824)
    NSColor(red: 0x0e / 255, green: 0x16 / 255, blue: 0x26 / 255, alpha: 1).setFill()
    NSBezierPath(roundedRect: tile, xRadius: 185, yRadius: 185).fill()

    let context = NSGraphicsContext.current!.cgContext
    context.translateBy(x: size / 2, y: size / 2)
    context.rotate(by: 5 * .pi / 180)  // the seal's tilt, as in the app
    let seal = NSRect(x: -260, y: -260, width: 520, height: 520)
    NSColor(red: 0xff / 255, green: 0x8a / 255, blue: 0x73 / 255, alpha: 1).setFill()
    NSBezierPath(roundedRect: seal, xRadius: 110, yRadius: 110).fill()

    let font = NSFont(name: "Songti SC Bold", size: 340) ?? NSFont(name: "Songti SC", size: 340)
        ?? NSFont.systemFont(ofSize: 340, weight: .bold)
    let text = NSAttributedString(string: "话", attributes: [
        .font: font,
        .foregroundColor: NSColor(red: 0x0b / 255, green: 0x12 / 255, blue: 0x20 / 255, alpha: 1),
    ])
    let bounds = text.size()
    text.draw(at: NSPoint(x: -bounds.width / 2, y: -bounds.height / 2 - 10))
    return true
}
let tiff = image.tiffRepresentation!
let png = NSBitmapImageRep(data: tiff)!.representation(using: .png, properties: [:])!
try! png.write(to: URL(fileURLWithPath: CommandLine.arguments[1]))
