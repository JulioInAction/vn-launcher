import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Toolkit;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Maneja la app en una pantalla virtual (Xvfb) para probarla de verdad desde el entorno Linux sin
 * escritorio: clics, teclas y capturas. Lo usan las sesiones de Claude; ver docs/handoff.md,
 * «Probar la interfaz».
 *
 * <p>Se ejecuta con un JDK que tenga AWT para X11 (en el entorno de pruebas, el 21; el 25 que compila
 * la app no trae libawt_xawt):
 * <pre>
 * DISPLAY=:99 /usr/lib/jvm/java-21-openjdk-amd64/bin/java tools/ui-driver/Drive.java \
 *     click:180:214 wait:1000 click:700:212 type:fate key:ENTER wait:7000 shot:/ruta/captura.png
 * </pre>
 *
 * Acciones, en orden:
 * <ul>
 *   <li>{@code click:x:y} y {@code dbl:x:y}: clic y doble clic con el botón principal;</li>
 *   <li>{@code type:texto}: escribe (solo caracteres que tengan tecla propia: ASCII sin tildes);</li>
 *   <li>{@code key:NOMBRE}: una tecla por su nombre de {@code KeyEvent.VK_*} (ENTER, ESCAPE, END...);</li>
 *   <li>{@code ctrl:NOMBRE}: Ctrl + esa tecla (ctrl:F, ctrl:A);</li>
 *   <li>{@code wheel:N} y {@code ctrlwheel:N}: rueda del ratón (N muescas; negativo = hacia arriba), sola o con
 *       Ctrl, sobre donde esté el puntero (el del último clic);</li>
 *   <li>{@code wait:ms}: espera;</li>
 *   <li>{@code shot:ruta.png}: captura de toda la pantalla.</li>
 * </ul>
 */
public class Drive {

    public static void main(String[] args) throws Exception {
        Robot robot = new Robot();
        robot.setAutoDelay(40);
        for (String action : args) {
            String[] p = action.split(":", 3);
            switch (p[0]) {
                case "click" -> click(robot, Integer.parseInt(p[1]), Integer.parseInt(p[2]), 1);
                case "dbl" -> click(robot, Integer.parseInt(p[1]), Integer.parseInt(p[2]), 2);
                case "type" -> {
                    for (char c : p[1].toCharArray()) {
                        int code = KeyEvent.getExtendedKeyCodeForChar(c);
                        robot.keyPress(code);
                        robot.keyRelease(code);
                    }
                }
                case "key" -> press(robot, keyCode(p[1]));
                case "ctrl" -> {
                    robot.keyPress(KeyEvent.VK_CONTROL);
                    press(robot, keyCode(p[1]));
                    robot.keyRelease(KeyEvent.VK_CONTROL);
                }
                case "wheel" -> robot.mouseWheel(Integer.parseInt(p[1]));
                case "ctrlwheel" -> {
                    robot.keyPress(KeyEvent.VK_CONTROL);
                    robot.mouseWheel(Integer.parseInt(p[1]));
                    robot.keyRelease(KeyEvent.VK_CONTROL);
                }
                case "wait" -> Thread.sleep(Long.parseLong(p[1]));
                case "shot" -> ImageIO.write(
                        robot.createScreenCapture(new Rectangle(Toolkit.getDefaultToolkit().getScreenSize())),
                        "png", new File(p[1]));
                default -> throw new IllegalArgumentException("Acción desconocida: " + action);
            }
        }
    }

    private static int keyCode(String name) throws ReflectiveOperationException {
        return (int) KeyEvent.class.getField("VK_" + name).get(null);
    }

    private static void press(Robot robot, int code) {
        robot.keyPress(code);
        robot.keyRelease(code);
    }

    private static void click(Robot robot, int x, int y, int times) throws InterruptedException {
        robot.mouseMove(x, y);
        Thread.sleep(150);
        for (int i = 0; i < times; i++) {
            robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
            robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
            Thread.sleep(80);
        }
        Thread.sleep(300);
    }
}
