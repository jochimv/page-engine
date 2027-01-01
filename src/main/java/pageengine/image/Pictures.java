package pageengine.image;

import java.util.HashMap;
import java.util.Map;
import pageengine.html.PageFiles;

/** The pictures that a page uses. Each file is read only once. */
public final class Pictures {

    private final PageFiles files;
    private final Map<String, Picture> byAddress = new HashMap<>();

    public Pictures(PageFiles files) {
        this.files = files;
    }

    /** Returns null if the picture is missing or cannot be read. */
    public Picture find(String address) {
        if (!byAddress.containsKey(address)) {
            byte[] file = files.read(address);
            byAddress.put(address, file == null ? null : Picture.read(file));
        }
        return byAddress.get(address);
    }
}
