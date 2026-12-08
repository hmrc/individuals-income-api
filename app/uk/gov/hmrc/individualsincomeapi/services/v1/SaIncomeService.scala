/*
 * Copyright 2023 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package uk.gov.hmrc.individualsincomeapi.services.v1

import play.api.mvc.RequestHeader
import uk.gov.hmrc.domain.Nino
import uk.gov.hmrc.http.{HeaderCarrier, UpstreamErrorResponse}
import uk.gov.hmrc.individualsincomeapi.connector.{IndividualsMatchingApiConnector, IntegrationPlatformConnector}
import uk.gov.hmrc.individualsincomeapi.domain.*
import uk.gov.hmrc.individualsincomeapi.domain.des.IpSAIncome
import uk.gov.hmrc.individualsincomeapi.domain.v1.*
import uk.gov.hmrc.individualsincomeapi.domain.v1.SandboxIncomeData.findByMatchId

import java.util.UUID
import javax.inject.{Inject, Named, Singleton}
import scala.concurrent.Future.{failed, successful}
import scala.concurrent.{ExecutionContext, Future}

trait SaIncomeService {
  def fetchSaFootprint(matchId: UUID, taxYearInterval: TaxYearInterval)(implicit
    hc: HeaderCarrier,
    request: RequestHeader
  ): Future[SaFootprint]

  def fetchReturnsSummary(matchId: UUID, taxYearInterval: TaxYearInterval)(implicit
    hc: HeaderCarrier,
    request: RequestHeader
  ): Future[Seq[SaTaxReturnSummaries]] =
    fetchSaIncomes(matchId, taxYearInterval)(desSAIncome => SaTaxReturnSummaries(desSAIncome))

  def fetchTrustsIncome(matchId: UUID, taxYearInterval: TaxYearInterval)(implicit
    hc: HeaderCarrier,
    request: RequestHeader
  ): Future[Seq[SaAnnualTrustIncomes]] =
    fetchSaIncomes(matchId, taxYearInterval)(desSAIncome => SaAnnualTrustIncomes(desSAIncome))

  def fetchForeignIncome(matchId: UUID, taxYearInterval: TaxYearInterval)(implicit
    hc: HeaderCarrier,
    request: RequestHeader
  ): Future[Seq[SaAnnualForeignIncomes]] =
    fetchSaIncomes(matchId, taxYearInterval)(desSAIncome => SaAnnualForeignIncomes(desSAIncome))

  def fetchPartnershipsIncome(matchId: UUID, taxYearInterval: TaxYearInterval)(implicit
    hc: HeaderCarrier,
    request: RequestHeader
  ): Future[Seq[SaAnnualPartnershipIncomes]] =
    fetchSaIncomes(matchId, taxYearInterval)(desSAIncome => SaAnnualPartnershipIncomes(desSAIncome))

  def fetchInterestsAndDividendsIncome(matchId: UUID, taxYearInterval: TaxYearInterval)(implicit
    hc: HeaderCarrier,
    request: RequestHeader
  ): Future[Seq[SaAnnualInterestAndDividendIncomes]] =
    fetchSaIncomes(matchId, taxYearInterval)(desSAIncome => SaAnnualInterestAndDividendIncomes(desSAIncome))

  def fetchUkPropertiesIncome(matchId: UUID, taxYearInterval: TaxYearInterval)(implicit
    hc: HeaderCarrier,
    request: RequestHeader
  ): Future[Seq[SaAnnualUkPropertiesIncomes]] =
    fetchSaIncomes(matchId, taxYearInterval)(desSAIncome => SaAnnualUkPropertiesIncomes(desSAIncome))

  def fetchPensionsAndStateBenefitsIncome(matchId: UUID, taxYearInterval: TaxYearInterval)(implicit
    hc: HeaderCarrier,
    request: RequestHeader
  ): Future[Seq[SaAnnualPensionAndStateBenefitIncomes]] =
    fetchSaIncomes(matchId, taxYearInterval)(desSAIncome => SaAnnualPensionAndStateBenefitIncomes(desSAIncome))

  def fetchEmploymentsIncome(matchId: UUID, taxYearInterval: TaxYearInterval)(implicit
    hc: HeaderCarrier,
    request: RequestHeader
  ): Future[Seq[SaAnnualEmployments]] =
    fetchSaIncomes(matchId, taxYearInterval)(desSAIncome => SaAnnualEmployments(desSAIncome))

  def fetchSelfEmploymentsIncome(matchId: UUID, taxYearInterval: TaxYearInterval)(implicit
    hc: HeaderCarrier,
    request: RequestHeader
  ): Future[Seq[SaAnnualSelfEmployments]] =
    fetchSaIncomes(matchId, taxYearInterval)(desSAIncome => SaAnnualSelfEmployments(desSAIncome))

  def fetchAdditionalInformation(matchId: UUID, taxYearInterval: TaxYearInterval)(implicit
    hc: HeaderCarrier,
    request: RequestHeader
  ): Future[Seq[SaAnnualAdditionalInformations]] =
    fetchSaIncomes(matchId, taxYearInterval)(desSAIncome => SaAnnualAdditionalInformations(desSAIncome))

  def fetchOtherIncome(matchId: UUID, taxYearInterval: TaxYearInterval)(implicit
    hc: HeaderCarrier,
    request: RequestHeader
  ): Future[Seq[SaAnnualOtherIncomes]] =
    fetchSaIncomes(matchId, taxYearInterval)(desSAIncome => SaAnnualOtherIncomes(desSAIncome))

  def fetchSaIncomeSources(matchId: UUID, taxYearInterval: TaxYearInterval)(implicit
    hc: HeaderCarrier,
    request: RequestHeader
  ): Future[Seq[SaIncomeSources]] =
    fetchSaIncomes(matchId, taxYearInterval)(SaIncomeSources.apply)

  protected def fetchSaIncomes[T](matchId: UUID, taxYearInterval: TaxYearInterval)(transform: IpSAIncome => T)(implicit
    hc: HeaderCarrier,
    request: RequestHeader
  ): Future[Seq[T]]
}

@Singleton
class SandboxSaIncomeService extends SaIncomeService {

  protected def fetchSaIncomes[T](matchId: UUID, taxYearInterval: TaxYearInterval)(
    transform: IpSAIncome => T
  )(implicit hc: HeaderCarrier, request: RequestHeader): Future[Seq[T]] =
    findByMatchId(matchId).map(_.saIncome) match {
      case Some(saIncomes) =>
        val selectedSaReturns = saIncomes.filter(s => s.isIn(taxYearInterval)).sortBy(_.taxYear.toInt).reverse
        successful(selectedSaReturns map (r => transform(r)))
      case None => failed(new MatchNotFoundException)
    }

  override def fetchSaFootprint(matchId: UUID, taxYearInterval: TaxYearInterval)(implicit
    hc: HeaderCarrier,
    request: RequestHeader
  ): Future[SaFootprint] =
    findByMatchId(matchId).map(_.saIncome) match {
      case Some(saIncomes) => successful(SaFootprint(saIncomes.filter(s => s.isIn(taxYearInterval))))
      case None            => failed(new MatchNotFoundException)
    }
}

@Singleton
class LiveSaIncomeService @Inject() (
  matchingConnector: IndividualsMatchingApiConnector,
  ipConnector: IntegrationPlatformConnector,
  cacheService: CacheService,
  @Named("retryDelay") retryDelay: Int
)(implicit ec: ExecutionContext)
    extends SaIncomeService {

  private def fetchSelfAssessmentIncome(nino: Nino, taxYearInterval: TaxYearInterval)(implicit
    hc: HeaderCarrier,
    requestHeader: RequestHeader
  ): Future[Seq[IpSAIncome]] = {
    val cacheId = SaCacheId(nino, taxYearInterval)
    cacheService
      .get[Seq[IpSAIncome]](cacheId, withRetry(ipConnector.fetchSelfAssessmentIncome(nino, taxYearInterval)))
  }

  private def withRetry[T](body: => Future[T]): Future[T] = body recoverWith {
    case UpstreamErrorResponse(_, 503, 503, _) => Thread.sleep(retryDelay); body
  }

  protected def fetchSaIncomes[T](matchId: UUID, taxYearInterval: TaxYearInterval)(
    transform: IpSAIncome => T
  )(implicit hc: HeaderCarrier, request: RequestHeader): Future[Seq[T]] =
    for {
      ninoMatch    <- matchingConnector.resolve(matchId)
      desSaIncomes <- fetchSelfAssessmentIncome(ninoMatch.nino, taxYearInterval)
    } yield desSaIncomes.sortBy(_.taxYear.toInt).reverse map (r => transform(r))

  override def fetchSaFootprint(matchId: UUID, taxYearInterval: TaxYearInterval)(implicit
    hc: HeaderCarrier,
    request: RequestHeader
  ): Future[SaFootprint] =
    for {
      ninoMatch    <- matchingConnector.resolve(matchId)
      desSaIncomes <- fetchSelfAssessmentIncome(ninoMatch.nino, taxYearInterval)
    } yield SaFootprint(desSaIncomes)
}
