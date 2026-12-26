package kg.ecla.techmarket;

import static org.junit.jupiter.api.Assertions.assertEquals;

import javafx.geometry.Dimension2D;
import javafx.geometry.Rectangle2D;

import org.junit.jupiter.api.Test;

class AppTest {

    @Test
    void theWindowIsNeverLargerThanTheFreePartOfTheScreen() {
        Rectangle2D large = new Rectangle2D(0, 0, 1920, 1032);
        Rectangle2D laptop = new Rectangle2D(0, 0, 1280, 752); // 1920 x 1200 pixels at 150 %, without the taskbar
        Rectangle2D small = new Rectangle2D(0, 0, 960, 600);

        assertEquals(App.START_SIZE, App.within(large, App.START_SIZE));
        assertEquals(new Dimension2D(1256, 752), App.within(laptop, App.START_SIZE));
        assertEquals(App.MIN_SIZE, App.within(laptop, App.MIN_SIZE));
        assertEquals(new Dimension2D(960, 600), App.within(small, App.START_SIZE));
        assertEquals(new Dimension2D(960, 600), App.within(small, App.MIN_SIZE), "or it could not be made to fit");
    }
}
