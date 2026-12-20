package pu.fmi.modelrent.homework.hw2;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import pu.fmi.modelrent.external.BillingService;
import pu.fmi.modelrent.external.NotificationService;
import pu.fmi.modelrent.model.Client;
import pu.fmi.modelrent.model.Job;
import pu.fmi.modelrent.model.enums.JobStatus;
import pu.fmi.modelrent.model.enums.Role;
import pu.fmi.modelrent.repository.ModelRepository;
import pu.fmi.modelrent.service.JobService;
import pu.fmi.modelrent.service.PriceCalculator;

import org.junit.jupiter.api.Test;

import pu.fmi.modelrent.exception.ModelRentException;
import pu.fmi.modelrent.external.PaymentDeclinedException;
import static org.assertj.core.api.Assertions.assertThatCode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;
/**
 * Домашна работа 2: Поддръжката на ModelRent.
 *
 * <p>Всички тестове от домашното се пишат в този клас. Полетата, анотациите, {@code @BeforeEach} и
 * помощните методи ги добавяте вие. Пример за тест към тикет: {@link TicketExampleTest}.
 */
class JobServiceTicketsTest {

  // ==================== Част 1. Тестът, на който никой не вярва ====================

  // 1а. Пуснете теста completeJobTest. Той се изпълнява 50 пъти, всички опити едновременно.
  //     Обяснете защо е бавен и защо понякога пада:
  //     напишете отговора като коментар над вашия тест от 1б.


  // 1б. Вашият тест: бърз и винаги с един и същ резултат.
  //     Когато е готов, изтрийте completeJobTest.
  /*
   * Старият тест е бавен, защото използва истинските
   * BillingService и NotificationService.
   * При изпълнението 3 от 50 опита се провалиха
   * с ModelRentException: Payment declined.
   * Външните услуги правят резултата непредвидим.
   */
  @Test
  void completeJobTest() {


    BillingService billingService = mock(BillingService.class);
    NotificationService notificationService =
            mock(NotificationService.class);


    JobService jobService = new JobService(
            new ModelRepository(),
            new PriceCalculator(),
            notificationService,
            billingService
    );


    Client ana = new Client("Ана", Role.STUDENT);


    Job job = jobService.submitJob(
            ana,
            "maritsa-small-1",
            10_000
    );


    jobService.startJob(job.getId());


    jobService.completeJob(job.getId());

    assertThat(job.getStatus())
            .isEqualTo(JobStatus.COMPLETED);

    assertThat(ana.getUsedTokensThisMonth())
            .isEqualTo(10_000L);

    assertThat(job.getModel().isBusy())
            .isFalse();

    verify(billingService, times(1))
            .charge(ana, job.getPrice());

    verify(notificationService, times(1))
            .send(ana, "Job #1 completed");
  }
  // ==================== Част 2. Пощенската кутия: основателно или не? ====================

  // Тикет #101
  @Test
  void paymentDeclinedTest() {

    BillingService billingService = mock(BillingService.class);

    NotificationService notificationService =
            mock(NotificationService.class);

    JobService jobService = new JobService(
            new ModelRepository(),
            new PriceCalculator(),
            notificationService,
            billingService
    );

    Client ana = spy(new Client("Ана", Role.STUDENT));

    Job job = jobService.submitJob(
            ana,
            "maritsa-small-1",
            10_000
    );

    jobService.startJob(job.getId());

    doThrow(new PaymentDeclinedException("Card declined"))
            .when(billingService)
            .charge(ana, job.getPrice());

    assertThatThrownBy(() -> jobService.completeJob(job.getId()))
            .isInstanceOf(ModelRentException.class)
            .hasMessage("Payment declined");

    assertThat(job.getStatus())
            .isEqualTo(JobStatus.RUNNING);

    assertThat(job.getModel().isBusy())
            .isTrue();

    assertThat(ana.getUsedTokensThisMonth())
            .isZero();

    verify(ana, never()).addUsedTokens(anyLong());

    verifyNoInteractions(notificationService);
  }
  // Тикет #102

  void freeJobTest() {

    BillingService billingService = mock(BillingService.class);
    NotificationService notificationService =
            mock(NotificationService.class);

    JobService jobService = new JobService(
            new ModelRepository(),
            new PriceCalculator(),
            notificationService,
            billingService
    );

    Client maria = new Client("Мария", Role.PHD);


    Job job = jobService.submitJob(
            maria,
            "maritsa-small-1",
            1
    );


    assertThat(job.getPrice())
            .isEqualByComparingTo("0.00");


    jobService.startJob(job.getId());
    jobService.completeJob(job.getId());


    verify(billingService, never())
            .charge(maria, job.getPrice());

    verifyNoInteractions(billingService);


    assertThat(job.getStatus())
            .isEqualTo(JobStatus.COMPLETED);


    verify(notificationService, times(1))
            .send(maria, "Job #1 completed");
  }
  // Тикет #103
  @Test
  void emailFailureTest() {

    BillingService billingService = mock(BillingService.class);
    NotificationService notificationService =
            mock(NotificationService.class);

    JobService jobService = new JobService(
            new ModelRepository(),
            new PriceCalculator(),
            notificationService,
            billingService
    );

    Client georgi = new Client("Георги", Role.PARTNER);

    Job job = jobService.submitJob(
            georgi,
            "maritsa-small-1",
            10_000
    );

    jobService.startJob(job.getId());


    doThrow(new RuntimeException("Email server unavailable"))
            .when(notificationService)
            .send(georgi, "Job #1 completed");


    assertThatCode(() -> jobService.completeJob(job.getId()))
            .doesNotThrowAnyException();


    assertThat(job.getStatus())
            .isEqualTo(JobStatus.COMPLETED);


    assertThat(job.getModel().isBusy())
            .isFalse();


    assertThat(georgi.getUsedTokensThisMonth())
            .isEqualTo(10_000L);


    verify(billingService, times(1))
            .charge(georgi, job.getPrice());


    verify(notificationService, times(1))
            .send(georgi, "Job #1 completed");
  }
  // Тикет #104
  @Test
  void paymentRetryTest() {

    BillingService billingService = mock(BillingService.class);
    NotificationService notificationService =
            mock(NotificationService.class);

    JobService jobService = new JobService(
            new ModelRepository(),
            new PriceCalculator(),
            notificationService,
            billingService
    );

    Client ana = spy(new Client("Ана", Role.STUDENT));

    Job job = jobService.submitJob(
            ana,
            "maritsa-small-1",
            10_000
    );

    jobService.startJob(job.getId());

    doThrow(new PaymentDeclinedException("Card declined"))
            .doNothing()
            .when(billingService)
            .charge(ana, job.getPrice());

    assertThatThrownBy(() -> jobService.completeJob(job.getId()))
            .isInstanceOf(ModelRentException.class)
            .hasMessage("Payment declined");

    // Задачата още работи
    assertThat(job.getStatus())
            .isEqualTo(JobStatus.RUNNING);

    assertThat(job.getModel().isBusy())
            .isTrue();

    assertThat(ana.getUsedTokensThisMonth())
            .isZero();

    verify(ana, never()).addUsedTokens(anyLong());

    verifyNoInteractions(notificationService);


    assertThatCode(() -> jobService.completeJob(job.getId()))
            .doesNotThrowAnyException();

    assertThat(job.getStatus())
            .isEqualTo(JobStatus.COMPLETED);


    assertThat(job.getModel().isBusy())
            .isFalse();


    assertThat(ana.getUsedTokensThisMonth())
            .isEqualTo(10_000L);

    verify(ana, times(1))
            .addUsedTokens(10_000L);


    verify(billingService, times(2))
            .charge(ana, job.getPrice());


    verify(notificationService, times(1))
            .send(ana, "Job #1 completed");
  }
  // Тикет #105
  @Test
  void freeJobUsesTokensTest() {

    BillingService billingService = mock(BillingService.class);
    NotificationService notificationService =
            mock(NotificationService.class);

    JobService jobService = new JobService(
            new ModelRepository(),
            new PriceCalculator(),
            notificationService,
            billingService
    );

    Client maria = new Client("Мария", Role.PHD);

    Job job = jobService.submitJob(
            maria,
            "maritsa-small-1",
            1
    );


    assertThat(job.getPrice())
            .isEqualByComparingTo("0.00");

    jobService.startJob(job.getId());
    jobService.completeJob(job.getId());


    assertThat(job.getStatus())
            .isEqualTo(JobStatus.COMPLETED);

    assertThat(maria.getUsedTokensThisMonth())
            .isEqualTo(1L);


    verifyNoInteractions(billingService);
  }
}
