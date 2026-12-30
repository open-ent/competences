package fr.openent.competences.security;

import org.entcore.common.user.UserInfos;
import org.junit.Assert;
import org.junit.Test;

import java.util.Arrays;

public class AccessWishFamilyTest {

    private static UserInfos user(String type, String id, String... children) {
        UserInfos user = new UserInfos();
        user.setType(type);
        user.setUserId(id);
        user.setChildrenIds(Arrays.asList(children));
        return user;
    }

    @Test
    public void leResponsableSaisitPourSesEnfantsSeulement() {
        Assert.assertTrue(AccessWishFamily.isAllowed(user("Relative", "p", "e1"), "e1", false));
        Assert.assertFalse(AccessWishFamily.isAllowed(user("Relative", "p", "e1"), "e2", false));
        Assert.assertFalse(AccessWishFamily.isAllowed(user("Relative", "p", "e1"), "e2", true));
    }

    @Test
    public void lEleveConsulteSansSaisir() {
        Assert.assertTrue(AccessWishFamily.isAllowed(user("Student", "e1"), "e1", true));
        Assert.assertFalse(AccessWishFamily.isAllowed(user("Student", "e1"), "e1", false));
        Assert.assertFalse(AccessWishFamily.isAllowed(user("Student", "e1"), "e2", true));
    }

    @Test
    public void lePersonnelNePasseePasParCetteVoie() {
        Assert.assertFalse(AccessWishFamily.isAllowed(user("Teacher", "t"), "e1", true));
        Assert.assertFalse(AccessWishFamily.isAllowed(user("Personnel", "a"), "e1", true));
    }
}
