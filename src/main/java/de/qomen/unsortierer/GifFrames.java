package de.qomen.unsortierer;

import java.awt.AlphaComposite;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.w3c.dom.Node;

/** GIF disposal and frame timing, decoded once off the render thread. */
public record GifFrames(int width, int height, List<Frame> frames, long duration) {
    public record Frame(int[] argb, long until) { }
    public int frameAt(long elapsed) {
        long time = Math.floorMod(elapsed, duration);
        for (int i = 0; i < frames.size(); i++) if (time < frames.get(i).until()) return i;
        return frames.size() - 1;
    }
    public static GifFrames decode(InputStream source) throws IOException {
        try (var input = new MemoryCacheImageInputStream(source)) {
            var readers = ImageIO.getImageReadersByFormatName("gif");
            if (!readers.hasNext()) throw new IOException("GIF-Decoder fehlt");
            var reader = readers.next();
            try {
                reader.setInput(input);
                Node logical = child(reader.getStreamMetadata().getAsTree("javax_imageio_gif_stream_1.0"), "LogicalScreenDescriptor");
                int width = number(logical, "logicalScreenWidth"), height = number(logical, "logicalScreenHeight");
                int count = reader.getNumImages(true);
                if (width < 1 || height < 1 || width > 1024 || height > 1024 || count < 1 || count > 500) throw new IOException("GIF zu groß");
                int outputWidth = Math.min(width, 480), outputHeight = Math.max(1, height * outputWidth / width);
                if ((long) outputWidth * outputHeight * count > 64_000_000) throw new IOException("GIF benötigt zu viel Speicher");
                BufferedImage canvas = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
                List<Frame> frames = new ArrayList<>();
                long duration = 0;
                for (int i = 0; i < count; i++) {
                    Node metadata = reader.getImageMetadata(i).getAsTree("javax_imageio_gif_image_1.0");
                    Node bounds = child(metadata, "ImageDescriptor"), control = child(metadata, "GraphicControlExtension");
                    String disposal = control.getAttributes().getNamedItem("disposalMethod").getNodeValue();
                    BufferedImage before = null;
                    if (disposal.equals("restoreToPrevious")) {
                        before = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
                        var copy = before.createGraphics(); copy.drawImage(canvas, 0, 0, null); copy.dispose();
                    }
                    int x = number(bounds, "imageLeftPosition"), y = number(bounds, "imageTopPosition");
                    var paint = canvas.createGraphics();
                    paint.drawImage(reader.read(i), x, y, null);
                    paint.dispose();
                    BufferedImage scaled = new BufferedImage(outputWidth, outputHeight, BufferedImage.TYPE_INT_ARGB);
                    var resize = scaled.createGraphics(); resize.drawImage(canvas, 0, 0, outputWidth, outputHeight, null); resize.dispose();
                    duration += Math.max(20, number(control, "delayTime") * 10L);
                    frames.add(new Frame(scaled.getRGB(0, 0, outputWidth, outputHeight, null, 0, outputWidth), duration));
                    if (disposal.equals("restoreToBackgroundColor")) {
                        var clear = canvas.createGraphics();
                        clear.setComposite(AlphaComposite.Clear);
                        clear.fillRect(x, y, number(bounds, "imageWidth"), number(bounds, "imageHeight"));
                        clear.dispose();
                    } else if (before != null) canvas = before;
                }
                return new GifFrames(outputWidth, outputHeight, List.copyOf(frames), duration);
            } finally { reader.dispose(); }
        }
    }
    private static Node child(Node parent, String name) throws IOException {
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) if (node.getNodeName().equals(name)) return node;
        throw new IOException("Ungültige GIF-Metadaten");
    }
    private static int number(Node node, String name) { return Integer.parseInt(node.getAttributes().getNamedItem(name).getNodeValue()); }
}
