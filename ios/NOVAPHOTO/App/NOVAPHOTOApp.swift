import SwiftUI

@main
struct NOVAPHOTOApp: App {
    var body: some Scene {
        WindowGroup { EditorView() }
    }
}

struct EditorView: View {
    @State private var image: UIImage?
    @State private var filter = "Original"
    @State private var brightness = 0.0
    @State private var contrast = 1.0
    @State private var prompt = ""
    @State private var message = "مرحبا! أنا NOVA AI. اختر صورة واكتب ما تريد تعديله."
    @State private var blueTheme = false
    @State private var showPicker = false
    @State private var saving = false

    private let filters = ["Original", "Vivid", "Cinematic", "Warm", "Cool", "Mono", "Portrait"]
    private var accent: Color { blueTheme ? Color.blue : Color(red: 1, green: 0.19, blue: 0.33) }

    var body: some View {
        ZStack {
            LinearGradient(colors: [Color(red: 0.035, green: 0.04, blue: 0.065), Color(red: 0.13, green: 0.06, blue: 0.11), Color(red: 0.03, green: 0.08, blue: 0.16)], startPoint: .topLeading, endPoint: .bottomTrailing).ignoresSafeArea()
            ScrollView {
                VStack(spacing: 16) {
                    header
                    HStack(spacing: 10) {
                        Button { showPicker = true } label: {
                            Label("إضافة صورة", systemImage: "plus.viewfinder").frame(maxWidth: .infinity)
                        }.buttonStyle(NovaButton(color: accent))
                        Button { blueTheme.toggle() } label: {
                            Text(blueTheme ? "أحمر + أزرق" : "أحمر + أسود").frame(maxWidth: .infinity)
                        }.buttonStyle(.bordered).tint(accent)
                    }
                    preview
                    VStack(alignment: .leading, spacing: 10) {
                        Text("الفلاتر الاحترافية").font(.headline).foregroundStyle(.white)
                        LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible()), GridItem(.flexible())], spacing: 8) {
                            ForEach(filters, id: \.self) { name in
                                Button(name) { filter = name }.font(.caption.weight(.semibold))
                                    .frame(maxWidth: .infinity).padding(.vertical, 11)
                                    .background(filter == name ? accent : Color.white.opacity(0.09))
                                    .foregroundStyle(.white).clipShape(RoundedRectangle(cornerRadius: 12))
                            }
                        }
                        Text("السطوع").foregroundStyle(.white)
                        Slider(value: $brightness, in: -0.3...0.3).tint(accent)
                        Text("التباين").foregroundStyle(.white)
                        Slider(value: $contrast, in: 0.6...1.8).tint(accent)
                    }.novaCard()
                    VStack(alignment: .leading, spacing: 10) {
                        Label("NOVA AI BOT", systemImage: "sparkles").font(.headline).foregroundStyle(.white)
                        Text(message).font(.subheadline).foregroundStyle(.white.opacity(0.75))
                        TextField("مثلاً: خلي الصورة سينمائية", text: $prompt)
                            .textFieldStyle(.roundedBorder)
                        Button { applySuggestion() } label: {
                            Label("طبق اقتراح AI", systemImage: "wand.and.stars").frame(maxWidth: .infinity)
                        }.buttonStyle(NovaButton(color: accent))
                        Text("المساعد يقترح فلاتر محلية حسب وصفك، ولا يرسل صورك لخادم خارجي.")
                            .font(.caption2).foregroundStyle(.white.opacity(0.45))
                    }.novaCard()
                    Button { saveImage() } label: {
                        Label(saving ? "جاري الحفظ..." : "حفظ الصورة المعدلة", systemImage: "square.and.arrow.down")
                            .frame(maxWidth: .infinity).padding(.vertical, 5)
                    }.buttonStyle(NovaButton(color: accent)).disabled(image == nil || saving)
                }.padding(16)
            }
        }
        .preferredColorScheme(.dark)
        .sheet(isPresented: $showPicker) {
            PhotoPicker { picked in
                if let picked {
                    image = picked; filter = "Original"; brightness = 0; contrast = 1
                    message = "تم اختيار الصورة. يمكنك الآن تعديلها."
                }
            }
        }
    }

    private var header: some View {
        HStack(spacing: 12) {
            Image(systemName: "camera.fill").font(.system(size: 26, weight: .bold))
                .foregroundStyle(.white).frame(width: 54, height: 54)
                .background(LinearGradient(colors: [.red, Color(red: 0.55, green: 0.06, blue: 0.18)], startPoint: .topLeading, endPoint: .bottomTrailing))
                .clipShape(RoundedRectangle(cornerRadius: 16))
            VStack(alignment: .leading, spacing: 3) {
                Text("NOVA PHOTO").font(.title2.bold()).foregroundStyle(.white)
                Text("مرحباً بك في مساحة الإبداع").font(.caption).foregroundStyle(.white.opacity(0.65))
            }
            Spacer()
            Image(systemName: "paintpalette.fill").foregroundStyle(accent)
        }.novaCard()
    }

    private var preview: some View {
        Group {
            if let image {
                Image(uiImage: processed(image)).resizable().scaledToFit().frame(maxWidth: .infinity).frame(height: 300)
                    .background(Color.black.opacity(0.25)).clipShape(RoundedRectangle(cornerRadius: 20))
            } else {
                VStack(spacing: 12) {
                    Image(systemName: "photo.badge.plus").font(.system(size: 48)).foregroundStyle(accent)
                    Text("صورتك غادي تبان هنا").foregroundStyle(.white)
                    Text("اضغط على إضافة صورة من هاتفك").font(.caption).foregroundStyle(.white.opacity(0.6))
                }.frame(maxWidth: .infinity).frame(height: 300).background(Color.white.opacity(0.06)).clipShape(RoundedRectangle(cornerRadius: 20))
            }
        }
    }

    private func processed(_ source: UIImage) -> UIImage {
        guard let input = CIImage(image: source) else { return source }
        var output = input
        let names: [String: String] = ["Vivid":"CIColorControls", "Cinematic":"CIColorControls", "Warm":"CITemperatureAndTint", "Cool":"CITemperatureAndTint", "Mono":"CIPhotoEffectMono", "Portrait":"CIColorControls"]
        if let name = names[filter], let f = CIFilter(name: name) {
            f.setValue(output, forKey: kCIInputImageKey)
            if name == "CIColorControls" {
                f.setValue(filter == "Vivid" || filter == "Portrait" ? 1.25 : 1.12, forKey: kCIInputSaturationKey)
                f.setValue(filter == "Cinematic" ? 1.12 : 1.0, forKey: kCIInputContrastKey)
            } else if name == "CITemperatureAndTint" {
                f.setValue(CIVector(x: filter == "Warm" ? 6500 : 9000, y: 0), forKey: "inputNeutral")
                f.setValue(CIVector(x: 6500, y: 0), forKey: "inputTargetNeutral")
            }
            output = f.outputImage ?? output
        }
        if let controls = CIFilter(name: "CIColorControls") {
            controls.setValue(output, forKey: kCIInputImageKey)
            controls.setValue(brightness, forKey: kCIInputBrightnessKey)
            controls.setValue(contrast, forKey: kCIInputContrastKey)
            output = controls.outputImage ?? output
        }
        let context = CIContext()
        guard let cg = context.createCGImage(output, from: output.extent) else { return source }
        return UIImage(cgImage: cg, scale: source.scale, orientation: source.imageOrientation)
    }

    private func applySuggestion() {
        guard image != nil else { message = "اختار صورة أولا، ثم نقدر نقترح عليك الفلتر."; return }
        let q = prompt.lowercased()
        if q.contains("cinema") || q.contains("سينما") || q.contains("سينمائي") { filter = "Cinematic" }
        else if q.contains("warm") || q.contains("دافئ") || q.contains("غروب") { filter = "Warm" }
        else if q.contains("mono") || q.contains("أبيض") || q.contains("أسود") { filter = "Mono" }
        else if q.contains("portrait") || q.contains("بورتريه") || q.contains("وجه") { filter = "Portrait" }
        else if q.contains("cool") || q.contains("بارد") || q.contains("أزرق") { filter = "Cool" }
        else { filter = "Vivid" }
        message = "طبقت اقتراح NOVA AI: \(filter). يمكنك تعديل السطوع والتباين قبل الحفظ."
    }

    private func saveImage() {
        guard let image else { return }
        saving = true
        UIImageWriteToSavedPhotosAlbum(processed(image), nil, nil, nil)
        message = "تم إرسال الصورة المعدلة إلى مكتبة الصور."
        saving = false
    }
}

struct NovaButton: ButtonStyle {
    let color: Color
    func makeBody(configuration: Configuration) -> some View {
        configuration.label.padding(.vertical, 12).background(color.opacity(configuration.isPressed ? 0.7 : 1))
            .foregroundStyle(.white).clipShape(RoundedRectangle(cornerRadius: 14))
    }
}

extension View {
    func novaCard() -> some View {
        padding(15).background(Color(red: 0.09, green: 0.10, blue: 0.14).opacity(0.96))
            .clipShape(RoundedRectangle(cornerRadius: 20))
    }
}

struct PhotoPicker: UIViewControllerRepresentable {
    var onPick: (UIImage?) -> Void
    func makeUIViewController(context: Context) -> UIImagePickerController {
        let picker = UIImagePickerController()
        picker.delegate = context.coordinator
        picker.sourceType = .photoLibrary
        return picker
    }
    func updateUIViewController(_ uiViewController: UIImagePickerController, context: Context) {}
    func makeCoordinator() -> Coordinator { Coordinator(onPick: onPick) }
    final class Coordinator: NSObject, UINavigationControllerDelegate, UIImagePickerControllerDelegate {
        let onPick: (UIImage?) -> Void
        init(onPick: @escaping (UIImage?) -> Void) { self.onPick = onPick }
        func imagePickerController(_ picker: UIImagePickerController, didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey : Any]) {
            onPick(info[.originalImage] as? UIImage); picker.dismiss(animated: true)
        }
        func imagePickerControllerDidCancel(_ picker: UIImagePickerController) { onPick(nil); picker.dismiss(animated: true) }
    }
}
