import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.*;
import java.util.*;
import java.util.stream.*;

public class DuplicateFinder {
    public static void main(String[] args) throws IOException {
        Path root = Path.of(args.length > 0 ? args[0] : ".");

        // Step 1: scan, skipping folders we cannot open
        List<Path> files = new ArrayList<>();
        Files.walkFileTree(root, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path f, BasicFileAttributes a) {
                if (a.isRegularFile() && a.size() > 0) files.add(f);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path f, IOException e) {
                return FileVisitResult.CONTINUE;
            }
        });

        // Step 2: group by size
        var bySize = files.stream()
                .collect(Collectors.groupingBy(f -> f.toFile().length()));

        // Step 3: group same-sized files by hash
        var byHash = bySize.values().stream()
                .filter(group -> group.size() > 1)
                .flatMap(List::stream)
                .parallel()
                .collect(Collectors.groupingByConcurrent(DuplicateFinder::hash));

        // Step 4: report
        byHash.forEach((key, group) -> {
            if (!key.startsWith("error") && group.size() > 1) {
                System.out.println("\nDuplicates:");
                group.forEach(f -> System.out.println("  " + f));
            }
        });
        System.out.println("\nScanned " + files.size() + " files");
    }

    static String hash(Path file) {
        try (var in = Files.newInputStream(file)) {
            var digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) != -1; ) {
                digest.update(buffer, 0, n);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (IOException | NoSuchAlgorithmException e) {
            return "error " + file;
        }
    }
}