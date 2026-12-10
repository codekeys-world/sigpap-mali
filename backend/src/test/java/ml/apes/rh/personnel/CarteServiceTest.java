package ml.apes.rh.personnel;

import static org.junit.jupiter.api.Assertions.*;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import java.io.ByteArrayInputStream;
import javax.imageio.ImageIO;
import ml.apes.rh.domain.Corps;
import ml.apes.rh.domain.Grade;
import ml.apes.rh.domain.Personnel;
import ml.apes.rh.domain.ServiceAp;
import org.junit.jupiter.api.Test;

class CarteServiceTest {

    private final CarteService service = new CarteService();

    private Personnel agent(boolean surveillant) {
        Personnel agent = new Personnel();
        agent.setSlug("agent-test");
        agent.setMatricule("AGENT-TEST");
        agent.setPrenom("Aminata");
        agent.setNom("Traore");
        agent.setSurveillant(surveillant);
        Corps corps = new Corps();
        corps.setNom("Corps administratif");
        agent.setCorpsActuel(corps);
        Grade grade = new Grade();
        grade.setNom("Inspecteur");
        grade.setCorps(corps);
        agent.setGradeActuel(grade);
        return agent;
    }

    private String recto(Personnel agent) throws Exception {
        byte[] pdf = service.generer(agent, null, null, "Le Directeur");
        PdfReader reader = new PdfReader(pdf);
        try {
            assertEquals(2, reader.getNumberOfPages());
            return new PdfTextExtractor(reader).getTextFromPage(1).replaceAll("\\s+", " ");
        } finally {
            reader.close();
        }
    }

    @Test
    void surveillanceCardShowsGradeWithoutCorpsAndFirstNameBeforeLastName() throws Exception {
        String text = recto(agent(true));
        assertTrue(text.contains("Aminata TRAORE"), text);
        assertTrue(text.contains("GRADE"), text);
        assertTrue(text.contains("Inspecteur"), text);
        assertFalse(text.contains("CORPS"), text);
        assertFalse(text.contains("Corps administratif"), text);
    }

    @Test
    void backIncludesTheFullPassageNoticeWithoutTruncation() throws Exception {
        byte[] pdf = service.generer(agent(true), null, null, "Le Directeur");
        PdfReader reader = new PdfReader(pdf);
        try {
            String text = new PdfTextExtractor(reader).getTextFromPage(2).replaceAll("\\s+", " ");
            assertTrue(text.contains("laisser librement circuler"), text);
            assertTrue(text.contains("protections nécessaires"), text);
            assertTrue(text.contains("présente carte en cas de besoin."), text);
            assertTrue(text.contains("service émetteur."), text);
        } finally {
            reader.close();
        }
    }

    @Test
    void nonSurveillanceCardKeepsCorpsWithoutGrade() throws Exception {
        String text = recto(agent(false));
        assertTrue(text.contains("CORPS"), text);
        assertTrue(text.contains("Corps administratif"), text);
        assertFalse(text.contains("GRADE"), text);
    }

    @Test
    void qrCodeContainsOnlyTheApprovedCardFields() throws Exception {
        var agent = agent(true);
        agent.setNom("Traoré");
        agent.setTelephone("70000000");
        agent.setEmail("prive@example.test");
        agent.setContactUrgence("Contact privé");
        agent.setFonction("Chef d’équipe");
        var affectation = new ServiceAp();
        affectation.setNom("Direction régionale");
        agent.setServiceCourant(affectation);
        assertEquals(
            """
            Carte de service
            Nom : Traoré
            Prénom : Aminata
            Matricule : AGENT-TEST
            N° de carte : AP-AGENT-TEST
            Grade : Inspecteur
            Fonction : Chef d’équipe
            Service : Direction régionale
            """.stripTrailing(),
            lireQr(agent)
        );
        agent.setSurveillant(false);
        String texte = lireQr(agent);
        assertTrue(texte.contains("Corps : Corps administratif"), texte);
        assertFalse(texte.contains("Grade :"), texte);
    }

    private String lireQr(Personnel agent) throws Exception {
        var image = ImageIO.read(new ByteArrayInputStream(service.genererQr(agent)));
        int width = image.getWidth();
        int height = image.getHeight();
        var pixels = image.getRGB(0, 0, width, height, null, 0, width);
        var qr = new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(width, height, pixels)));
        return new QRCodeReader().decode(qr).getText();
    }
}
