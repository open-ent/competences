package fr.openent.competences.security;

import org.entcore.common.user.UserInfos;
import org.junit.Assert;
import org.junit.Test;

import java.util.Arrays;

public class AccessOwnArchivedBulletinsTest {

    private static UserInfos user(String type, String id, String... children) {
        UserInfos user = new UserInfos();
        user.setType(type);
        user.setUserId(id);
        if (children.length > 0) user.setChildrenIds(Arrays.asList(children));
        return user;
    }

    @Test
    public void unEleveNeVoitQueSesBulletins() {
        Assert.assertTrue(AccessOwnArchivedBulletins.isAllowed(user("Student", "e1"), "e1"));
        Assert.assertFalse(AccessOwnArchivedBulletins.isAllowed(user("Student", "e1"), "e2"));
    }

    @Test
    public void unResponsableNeVoitQueSesEnfants() {
        Assert.assertTrue(AccessOwnArchivedBulletins.isAllowed(user("Relative", "p1", "e1", "e3"), "e3"));
        Assert.assertFalse(AccessOwnArchivedBulletins.isAllowed(user("Relative", "p1", "e1"), "e2"));
        Assert.assertFalse(AccessOwnArchivedBulletins.isAllowed(user("Relative", "p1"), "e1"));
    }

    @Test
    public void lesPersonnelsEtLesRequetesIncompletesSontRefuses() {
        Assert.assertFalse(AccessOwnArchivedBulletins.isAllowed(user("Teacher", "t1"), "e1"));
        Assert.assertFalse(AccessOwnArchivedBulletins.isAllowed(user("Personnel", "d1"), "e1"));
        Assert.assertFalse(AccessOwnArchivedBulletins.isAllowed(user("Relative", "p1", "e1"), null));
        Assert.assertFalse(AccessOwnArchivedBulletins.isAllowed(null, "e1"));
    }
}
