public class TestMain {
    public static void main(String[] args) throws Exception {
        StringBuilder sb = new StringBuilder();
        sb.append("HUICL-JVM-OK java.version=").append(System.getProperty("java.version")).append("\n");
        sb.append("java.home=").append(System.getProperty("java.home")).append("\n");
        sb.append("cwd=").append(new java.io.File(".").getAbsolutePath()).append("\n");
        sb.append("args=").append(java.util.Arrays.toString(args)).append("\n");
        System.out.print(sb);
        String home = System.getProperty("user.home");
        try {
            java.io.File out = new java.io.File(home, "test-out.txt");
            java.io.FileOutputStream fos = new java.io.FileOutputStream(out);
            fos.write(sb.toString().getBytes("UTF-8"));
            fos.close();
            out.setReadable(true, false);
        } catch (Throwable t) {
            System.out.println("write failed: " + t);
        }
    }
}
