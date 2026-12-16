import AppKit

// pack/sugar 的日期页是已审定的方糖素材，不可用拟物脚本覆盖。
fputs("此脚本属于拟物风格，不能用于方糖。方糖日期页已作为资源保存。\n", stderr)
exit(1)

// The launcher requests calendar_d1 ... calendar_d31 by date.
// Render real two-ring calendar pages independently of the app illustration catalog.
let project = URL(fileURLWithPath: #filePath).deletingLastPathComponent().deletingLastPathComponent()
let output = project.appendingPathComponent("res/drawable-nodpi")
func color(_ rgb:Int) -> NSColor {
    NSColor(srgbRed:CGFloat(rgb>>16)/255, green:CGFloat((rgb>>8)&255)/255,
            blue:CGFloat(rgb&255)/255, alpha:1)
}
func face(_ x:CGFloat,_ y:CGFloat,_ w:CGFloat,_ h:CGFloat,_ r:CGFloat,_ tones:[Int],_ angle:CGFloat = -90) {
    let p=NSBezierPath(roundedRect:NSRect(x:x,y:y,width:w,height:h),xRadius:r,yRadius:r)
    NSGradient(colors:tones.map(color))!.draw(in:p,angle:angle)
}
for day in 1...31 {
    let page=NSBitmapImageRep(bitmapDataPlanes:nil,pixelsWide:256,pixelsHigh:256,bitsPerSample:8,
        samplesPerPixel:4,hasAlpha:true,isPlanar:false,colorSpaceName:.deviceRGB,bytesPerRow:0,bitsPerPixel:0)!
    NSGraphicsContext.current=NSGraphicsContext(bitmapImageRep:page)
    face(16,11,224,210,23,[0x8e3020,0x77271c,0x452621])
    face(17,16,222,198,22,[0xfff8e8,0xab8f76])
    for layer in 0...3 {
        face(17,18+CGFloat(layer)*3,222,176,21,[0xe0d3bd,0xfffaee,0xc3af97])
    }
    face(17,30,222,173,20,[0xcbaf95,0xfff7e6,0xfffcf4,0xfffdf9,0xeee1cf])
    face(16,165,224,64,20,[0xff8757,0xd43e24,0xc83820,0x852114])
    face(16,165,224,24,1,[0xc53620,0xbc2c19,0x852114])
    face(16,165,224,2,0,[0xaa3c28,0x681d13])
    for x:CGFloat in [69,187] {
        face(x-16,181,32,32,16,[0x993b23,0xff9772])
        face(x-13,184,26,26,13,[0x342119,0x5b2316])
        face(x-9,190,18,55,9,[0x4e3930,0x7f7e79,0xfbffff,0xb8b4aa,0x676764,0x342b26],0)
        face(x-7,231,14,13,6,[0xfffef8,0xa5a6a3,0x81827e])
    }
    let n=String(day) as NSString
    let font=NSFont(name:"Georgia-Bold",size:110) ?? NSFont.boldSystemFont(ofSize:110)
    let glyphs=NSAttributedString(string:n as String,attributes:[.font:font])
    let bounds=CTLineGetBoundsWithOptions(CTLineCreateWithAttributedString(glyphs),.useGlyphPathBounds)
    let pt=NSPoint(x:128-bounds.midX,y:97-bounds.midY)
    NSGraphicsContext.current!.cgContext.textPosition=pt
    let ink=(day==1 || day==15) ? 0xb23020:0x372a24
    CTLineDraw(CTLineCreateWithAttributedString(NSAttributedString(string:n as String,attributes:[.font:font,.foregroundColor:color(ink)])),NSGraphicsContext.current!.cgContext)
    NSGraphicsContext.current=nil
    try page.representation(using:.png,properties:[:])!.write(to:output.appendingPathComponent("calendar_d\(day).png"))
}
