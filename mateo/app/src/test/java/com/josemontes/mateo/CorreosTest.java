package com.josemontes.mateo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.Context;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.util.List;

/** Los avisos del agente de correos en el teléfono. Solo datos inventados y sin internet. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CorreosTest {
    private Context c;

    @Before
    public void antes() {
        c = RuntimeEnvironment.getApplication();
        c.getSharedPreferences("mateo", 0).edit().clear().commit();
        Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.POST_NOTIFICATIONS);
    }

    @Test
    public void elAvisoDelAgenteSaleEnSuPropioCanal() {
        Avisos.correos(c, "Zeus le contestó a Luis (prueba)", "Precio del corte · «¡Hola, Luis!»");
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        assertNotNull("se crea el canal «Correos»", nm.getNotificationChannel(Avisos.CORREOS));
        List<Notification> todas = Shadows.shadowOf(nm).getAllNotifications();
        assertEquals(1, todas.size());
        Notification n = todas.get(0);
        assertEquals(Avisos.CORREOS, n.getChannelId());
        assertEquals("Zeus le contestó a Luis (prueba)", n.extras.getString(Notification.EXTRA_TITLE));
        assertNotNull("tocarlo abre Zeus", n.contentIntent);
    }

    @Test
    public void laRevisionDeCorreosQuedaCadaQuinceMinutosYSobreviveAlReinicio() {
        Alarmas.programarCorreos(c);
        JobInfo j = c.getSystemService(JobScheduler.class).getPendingJob(Alarmas.JOB_CORREOS);
        assertNotNull(j);
        assertEquals(15 * 60 * 1000L, j.getIntervalMillis());
        assertTrue(j.isPersisted());
        Alarmas.programarCorreos(c); // no se duplica
        assertEquals(1, c.getSystemService(JobScheduler.class).getAllPendingJobs().stream().filter(x -> x.getId() == Alarmas.JOB_CORREOS).count());
    }

    @Test
    public void sinCorreosConectadosNoSePreguntaNadaNiSeAvisa() {
        Revisor.correos(c);
        assertEquals(0, Shadows.shadowOf(c.getSystemService(NotificationManager.class)).getAllNotifications().size());
        assertEquals(0L, Red.prefs(c).getLong("correo_aviso_t", 0));
        assertEquals("", Revisor.correosDeHoy(c));
    }
}
