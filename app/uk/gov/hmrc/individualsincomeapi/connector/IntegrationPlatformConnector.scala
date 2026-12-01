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

package uk.gov.hmrc.individualsincomeapi.connector

import play.api.Logging
import play.api.libs.json.Reads
import play.api.mvc.RequestHeader
import uk.gov.hmrc.domain.Nino
import uk.gov.hmrc.http.HttpReads.Implicits.*
import uk.gov.hmrc.http.client.HttpClientV2
import uk.gov.hmrc.http.{HeaderCarrier, HeaderNames, StringContextOps, TooManyRequestException, UpstreamErrorResponse}
import uk.gov.hmrc.individualsincomeapi.domain.*
import uk.gov.hmrc.individualsincomeapi.domain.des.{IpEmployment, IpEmployments, IpSAIncome}
import uk.gov.hmrc.individualsincomeapi.domain.v1.JsonFormatters.*
import uk.gov.hmrc.individualsincomeapi.play.RequestHeaderUtils.CLIENT_ID_HEADER
import uk.gov.hmrc.individualsincomeapi.util.Interval
import uk.gov.hmrc.play.bootstrap.config.ServicesConfig

import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Base64
import java.util.UUID.randomUUID
import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
trait IntegrationPlatformConnector(http: HttpClientV2)(implicit ec: ExecutionContext) extends Logging {

  def serviceUrl: String
  def setHeaders(): Seq[(String, String)]
  def extractCorrelationId: RequestHeader => Seq[(String, String)]
  def ipName: String

  def fetchEmployments(nino: Nino, interval: Interval)(implicit
    hc: HeaderCarrier,
    request: RequestHeader,
    ec: ExecutionContext
  ): Future[Seq[IpEmployment]] = {
    val fromDate = interval.fromDate.toLocalDate
    val toDate = interval.toDate.toLocalDate

    val employmentsUrl = s"$serviceUrl/individuals/nino/$nino/employments/income?from=$fromDate&to=$toDate"

    recover[IpEmployment](
      http
        .get(url"$employmentsUrl")
        .transform(_.addHttpHeaders(setHeaders() ++ extractCorrelationId(request)*))
        .execute[IpEmployments]
        .map(_.employments)
    )
  }

  def fetchSelfAssessmentIncome(nino: Nino, taxYearInterval: TaxYearInterval)(implicit
    hc: HeaderCarrier,
    request: RequestHeader,
    ec: ExecutionContext
  ): Future[Seq[IpSAIncome]] = {

    val fromTaxYear = taxYearInterval.fromTaxYear.endYr
    val toTaxYear = taxYearInterval.toTaxYear.endYr
    val originator = hc.extraHeaders.toMap.get(CLIENT_ID_HEADER).map(id => s"MDTP_CLIENTID=$id").getOrElse("-")

    implicit val saIncomeReads: Reads[IpSAIncome] = IpSAIncome.desReads

    val saIncomeUrl =
      s"$serviceUrl/individuals/nino/$nino/self-assessment/income?startYear=$fromTaxYear&endYear=$toTaxYear"
    recover[IpSAIncome](
      http
        .get(url"$saIncomeUrl")
        .transform(_.addHttpHeaders(setHeaders() ++ extractCorrelationId(request) :+ ("OriginatorId" -> originator)*))
        .execute[Seq[IpSAIncome]]
    )
  }

  def recover[A](x: Future[Seq[A]]): Future[Seq[A]] = x.recoverWith {
    case UpstreamErrorResponse(_, 404, _, _) =>
      Future.successful(Seq.empty)
    case UpstreamErrorResponse(msg, 429, _, _) =>
      logger.warn(s"$ipName Rate limited: $msg")
      Future.failed(new TooManyRequestException(msg))
  }
}

class DesConnector @Inject() (servicesConfig: ServicesConfig, http: HttpClientV2)(implicit ec: ExecutionContext)
    extends IntegrationPlatformConnector(http) {

  val ipName = "DES"

  def serviceUrl: String = servicesConfig.baseUrl("des")

  private def desBearerToken: String = servicesConfig.getString("microservice.services.des.authorization-token")
  private lazy val desEnvironment = servicesConfig.getString("microservice.services.des.environment")

  def setHeaders(): Seq[(String, String)] = Seq(
    HeaderNames.authorisation -> s"Bearer $desBearerToken",
    "Environment"             -> desEnvironment,
    "Source"                  -> "MDTP"
  )

  val extractCorrelationId: RequestHeader => Seq[(String, String)] = {
    val xHeader = "X-Correlation-ID"
    req =>
      req.headers
        .get(xHeader)
        .fold(Seq.empty)(headerValue => Seq(xHeader -> headerValue))
  }
}

class HipConnector @Inject() (servicesConfig: ServicesConfig, http: HttpClientV2)(implicit ec: ExecutionContext)
    extends IntegrationPlatformConnector(http) {

  val ipName = "HIP"

  def serviceUrl: String = servicesConfig.baseUrl("hip")

  private lazy val hipClientID = servicesConfig.getString("microservice.services.hip.clientID")
  private lazy val hipClientSecret = servicesConfig.getString("microservice.services.hip.clientSecret")

  protected def genHipAuthToken: String =
    Base64.getEncoder.encodeToString(s"$hipClientID:$hipClientSecret".getBytes(StandardCharsets.UTF_8))

  protected def genCorrelationId: String = randomUUID.toString
  protected def genXReceiptDate: String =
    DateTimeFormatter.ISO_INSTANT.format(Instant.now().truncatedTo(ChronoUnit.SECONDS))

  def setHeaders(): Seq[(String, String)] = Seq(
    "Authorization"         -> s"Basic $genHipAuthToken",
    "Content-Type"          -> "application/json",
    "X-Receipt-Date"        -> genXReceiptDate,
    "X-Transmitting-System" -> "HIP"
  )

  // return either the hip correlationId otherwise the X-Correlation-ID
  val extractCorrelationId: RequestHeader => Seq[(String, String)] = {
    val (xHeader, hipHeader) = ("X-Correlation-ID", "correlationId")
    req =>
      (
        req.headers.toSimpleMap.find { case (key, _) => key == hipHeader }
          orElse req.headers.toSimpleMap.find { case (key, _) => key == xHeader }
      )
        .map { case (_, headerValue) => headerValue }
        .fold(Seq(hipHeader -> genCorrelationId))(headerValue => Seq(hipHeader -> headerValue))
  }

}
