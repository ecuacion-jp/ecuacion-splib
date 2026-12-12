/*
 * Copyright © 2012 ecuacion.jp (info@ecuacion.jp)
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
package jp.ecuacion.splib.web.form;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import jp.ecuacion.lib.core.util.PropertiesFileUtil;
import jp.ecuacion.splib.web.item.HtmlItemContainer;
import jp.ecuacion.splib.web.util.SplibSecurityUtil.RolesAndAuthoritiesBean;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Sort.Direction;

/**
 * Stores data for search.
 */
public abstract class SplibSearchForm extends SplibGeneralForm {
  public static final String DIRECTION_ASC = "asc";
  public static final String DIRECTION_DESC = "desc";

  /** The maximum of recordsInScreen by default, which is the largest choice on the list page. */
  public static final int DEFAULT_MAX_RECORDS_IN_SCREEN = 100;

  /** The form of an item property path, like {@code acc.name}. */
  private static final Pattern SORT_ITEM_PATTERN =
      Pattern.compile("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)*");

  /**
   * On the search and list screen, search conditions specified by the user should be retained.
   *
   * <p>On the other hand, when the screen is accessed without search conditions
   * (e.g. from a menu link), it is preferable to search using the previously saved conditions
   * rather than saving the empty conditions. This flag handles that branching.</p>
   */
  private boolean requestFromSearchForm;

  /**
   * Expresses whether the form is just created with no search conditions.
   * 
   * <p>Only when this is true, you should set initial search condition at your
   *     searchListService#page().</p>
   * 
   * <p>This is null right after the first constructed with default initial condition.
   *     In SplibSearchListController#getProperSearchForm(Model, FST) changes it to "true".
   *     Next time this passes the method above, it again changes to "false".</p>
   */
  @Nullable
  private Boolean newlyCreated;

  /**
   * Specifies whether the form is prepared, which means "prepareForm" method is applied.
   */
  private boolean prepared = false;

  // Fields needed for search.
  protected String sortItem;
  protected String direction;
  protected Integer page;
  protected Integer recordsInScreen;

  /** Received from service and used when creating the pager. */
  @Nullable
  protected Integer numberOfRecords;

  public boolean isPrepared() {
    return prepared;
  }

  public void setPrepared(boolean prepared) {
    this.prepared = prepared;
  }

  /**
   * Gets getDefaultSortItem.
   * 
   * @return String
   */
  protected abstract String getDefaultSortItem();

  /** Default value is set here but can be changed per individual form. */
  protected String getDefaultDirection() {
    return DIRECTION_ASC;
  }

  /**
   * Constructs a new instance.
   */
  public SplibSearchForm() {
    // Set default values.
    this.sortItem = getDefaultSortItem();
    this.direction = getDefaultDirection();
    this.page = 0;
    this.recordsInScreen = 5;
  }

  public boolean isRequestFromSearchForm() {
    return requestFromSearchForm;
  }

  public void setRequestFromSearchForm(boolean requestFromSearchForm) {
    this.requestFromSearchForm = requestFromSearchForm;
  }

  /** 
   * Returns true when the search conditions in the form is newly created 
   *     and it's the right time to set initial conditions at searchListService#page().
   */
  @SuppressWarnings("null")
  public boolean getNewlyCreated() {
    return newlyCreated == null ? false : newlyCreated;
  }

  /** 
   * "getNewlyCreated()" does not return null to simplify its usage from general users.
   * Otherwise the code inside want to know if the value is null, 
   * so the method obtaining raw value (means it may return null) prepared.
   */
  public @Nullable Boolean getNewlyCreatedRawValue() {
    return newlyCreated;
  }

  public void setNewlyCreated(Boolean newlyCreated) {
    this.newlyCreated = newlyCreated;
  }

  public String getSortItem() {
    return sortItem;
  }

  /**
   * Gets SortItemWithDefault.
   * 
   * @return String
   */
  public String getSortItemWithDefault() {
    String rtn = (sortItem == null) ? getDefaultSortItem() : sortItem;
    return Objects.requireNonNull(rtn);
  }

  /**
   * Sets sortItem.
   *
   * <p>The value comes from the request, so it's replaced with {@link #getDefaultSortItem()}
   *     when it's not in the form of an item property path (like {@code acc.name}), or when
   *     {@link #getSortableItems()} returns items and it's not one of them.</p>
   *
   * @param sortItem sortItem
   */
  public void setSortItem(@Nullable String sortItem) {
    Set<String> sortableItems = getSortableItems();
    if (sortItem != null && SORT_ITEM_PATTERN.matcher(sortItem).matches()
        && (sortableItems == null || sortableItems.contains(sortItem))) {
      this.sortItem = sortItem;

    } else {
      this.sortItem = getDefaultSortItem();
    }
  }

  /**
   * Returns the items which can be sorted by, or {@code null} to allow any item.
   *
   * <p>Returns {@code null} by default. Since sortItem comes from the request, any property of
   *     the entity can be sorted by, including the ones not shown in the list, which tells the
   *     order of their values. Override it to allow only the items shown in the list.</p>
   *
   * @return the items which can be sorted by, or {@code null} to allow any item
   */
  protected @Nullable Set<String> getSortableItems() {
    return null;
  }

  public String getDirection() {
    return direction;
  }

  public Sort.Direction getDirectionEnum() {
    return (direction != null && direction.equals(DIRECTION_DESC)) ? Direction.DESC
        : Direction.ASC;

  }

  public void setDirection(String direction) {
    this.direction = direction;
  }

  /**
   * Returns next direction.
   * 
   * @param sortItem sortItem
   * @return String
   */
  public String nextDirection(String sortItem) {
    if (this.sortItem != null && this.sortItem.equals(sortItem)
        && getDirection().equals(DIRECTION_ASC)) {
      return DIRECTION_DESC;

    } else {
      return DIRECTION_ASC;
    }
  }

  public Integer getPage() {
    return page;
  }

  /**
   * Sets page.
   *
   * <p>The value comes from the request, so a negative value is replaced with {@code 0}.</p>
   *
   * @param page page
   */
  public void setPage(@Nullable Integer page) {
    this.page = page == null || page < 0 ? Integer.valueOf(0) : page;
  }

  public Integer getRecordsInScreen() {
    return recordsInScreen;
  }

  /**
   * Sets recordsInScreen.
   *
   * <p>The value comes from the request, so it's kept within {@code 1} to
   *     {@link #getMaxRecordsInScreen()}: a value less than {@code 1} is ignored,
   *     and a value more than the maximum is replaced with the maximum.
   *     Otherwise a huge value would load all the records at once.</p>
   *
   * @param recordsInScreen recordsInScreen
   */
  public void setRecordsInScreen(@Nullable Integer recordsInScreen) {
    if (recordsInScreen == null || recordsInScreen < 1) {
      return;
    }

    this.recordsInScreen = Math.min(recordsInScreen, getMaxRecordsInScreen());
  }

  /**
   * Returns the maximum of recordsInScreen.
   *
   * <p>{@link #DEFAULT_MAX_RECORDS_IN_SCREEN} by default, which is the largest choice on the
   *     list page. Override it to allow more.</p>
   *
   * @return the maximum of recordsInScreen
   */
  protected int getMaxRecordsInScreen() {
    return DEFAULT_MAX_RECORDS_IN_SCREEN;
  }

  /**
   * The value is assumed to be set via setNumberOfRecordsAndAdjustCurrentPageNumger().
   * If numRecTotal is set by any other means the processing will not work correctly,
   * so the normal setter has been intentionally removed.
   */
  public @Nullable Integer getNumberOfRecords() {
    return numberOfRecords;
  }

  /**
   * Sets number of records and adjust current page number.
   * 
   * @param numberOfRecords numberOfRecords
   */
  public void setNumberOfRecordsAndAdjustCurrentPageNumger(Long numberOfRecords) {
    this.numberOfRecords = numberOfRecords.intValue();

    // Page adjustment.
    changePageIfThePageNumberExceedsTheLast();
  }

  /**
   * Changes to the last page if the current page exceeds the last page that has records,
   * since going beyond the last page causes unexpected behavior.
   */
  private void changePageIfThePageNumberExceedsTheLast() {

    // Last page derived from record count (zero-based page number used by Pager).
    int numRec = java.util.Objects.requireNonNull(numberOfRecords);
    int lastPageFromRecordCount =
        numRec / recordsInScreen + (numRec % recordsInScreen > 0 ? 1 : 0) - 1;

    // Correct: when search result is 0 records, lastPageFromRecordCount becomes -1.
    if (lastPageFromRecordCount < 0) {
      lastPageFromRecordCount = 0;
    }

    if (getPage() > lastPageFromRecordCount) {
      page = lastPageFromRecordCount;
    }
  }

  public PageRequest getPageRequest() {
    return PageRequest.of(getPage(), getRecordsInScreen(),
        Sort.by(new Sort.Order(getDirectionEnum(), getSortItemWithDefault())));
  }

  /**
   * Generates the list of PagerInfo to build the pager.
   *
   * <p>Rules for building the pager:<br>
   * </p>
   * <ul>
   * <li>If the record count is 0 or is at most recordsInScreen, the pager is not shown.</li>
   * <li>From the condition above, when the pager is shown there are always 2 or more pages.</li>
   * <li>"Previous" and "Next" cells are always present as long as the pager exists.
   * When on page 1 Previous is disabled; when on the last page (or beyond) Next is disabled.
   * (The "or beyond" qualifier is added because:</li>
   * <li>Originally 50 records existed shown 5 per page (10 pages), but after displaying the
   * screen 30 records were deleted. If the user then clicks page 10, PageRequest tries to fetch
   * page 10 and returns 0 records — but since this is not an error and is infrequent, it is
   * accepted and page 10 is shown as the last page in the pager.
   * If Previous is clicked in that state, page 9 (also with no data) is shown, and that
   * is also accepted. (Sudden mass deletion is unlikely in normal operation, and navigating
   * back to page 1 will show that the count decreased.)<br>
   * NOTE: When display count or search conditions are changed simultaneously this situation
   * occurs fairly often, so a process was added to change the current page to the last page
   * when it exceeds the last page.
   * (setNumberOfRecordsAndAdjustCurrentPageNumger()
   * -&gt; changePageIfThePageNumberExceedsTheLast())
   * The logic of this process is left as-is for now; it can be removed once confirmed
   * to be definitely unnecessary.</li>
   * <li>Navigation uses "Previous"/"Next", and only the current page, page 1, and the last
   * page are shown as numbered cells. (Showing the next page number link and Next would be
   * redundant.)</li>
   * <li>If the page adjacent to the current page is neither page 1 nor the last page, a
   * non-clickable "..." cell is inserted between them.</li>
   * <li>In short, denoting non-clickable cells with (*), the pager appears as follows:
   * <ul>
   * <li>2 total pages, current page 1: Previous(*)|1|2|Next(*)</li>
   * <li>3 total pages, current page 1: Previous(*)|1|...(*)|3|Next</li>
   * <li>3 total pages, current page 2: Previous|1|2|3|Next</li>
   * <li>4 total pages, current page 1: Previous(*)|1|...(*)|4|Next</li>
   * <li>4 total pages, current page 2: Previous|1|2|...(*)|4|Next</li>
   * <li>5 total pages, current page 3: Previous|1|...(*)|3|...(*)|5|Next</li>
   * </ul>
   * </li>
   * </ul>
   */
  public List<PagerInfo> getPagerInfoList(Locale locale) {
    final String labelPrev =
        PropertiesFileUtil.getItemName(locale, "jp.ecuacion.splib.web.common.label.prev");
    final String labelNext =
        PropertiesFileUtil.getItemName(locale, "jp.ecuacion.splib.web.common.label.next");

    List<PagerInfo> rtnList = new ArrayList<>();
    PageRequest pageRequest = getPageRequest();

    // Return empty list when pager is not shown.
    int numRec2 = java.util.Objects.requireNonNull(numberOfRecords);
    if (numRec2 <= recordsInScreen) {
      return rtnList;
    }

    // Generate the Previous cell first.
    // Previous is clickable when the current page is 2nd or later.
    rtnList.add(pageRequest.getPageNumber() > 0
        ? new PagerInfo(labelPrev, false, pageRequest.getPageNumber() - 1)
        : new PagerInfo(labelPrev));

    // Next cell is always 1. If current page is 1 it's active, otherwise ""; never disabled.
    rtnList.add(new PagerInfo("1", pageRequest.getPageNumber() == 0, 0));

    // The "..." cell comes next when: current page is 1 and there are 3+ total pages,
    // or current page is 3 or later.
    if ((pageRequest.getPageNumber() == 0 && numRec2 > recordsInScreen * 2)
        || pageRequest.getPageNumber() >= 2) {
      rtnList.add(new PagerInfo("..."));
    }

    // Last page derived from record count (zero-based page number used by Pager).
    int lastPageFromRecordCount =
        numRec2 / recordsInScreen + (numRec2 % recordsInScreen > 0 ? 1 : 0) - 1;

    // The number sandwiched between page 1 and the last page.
    // Skipped when current page is 1 or the last page.
    boolean needsSandwichedNumber =
        pageRequest.getPageNumber() != 0 && pageRequest.getPageNumber() < lastPageFromRecordCount;
    if (needsSandwichedNumber) {
      // The sandwiched page is always active.
      rtnList.add(new PagerInfo(Integer.toString(pageRequest.getPageNumber() + 1), true,
          pageRequest.getPageNumber()));
    }

    // Trailing "..." shown when current page is 2 or more pages before the last.
    // Without the additional condition this would render "Previous|1|...|...|5|Next",
    // so it is further limited to show only when a sandwiched number exists.
    if (pageRequest.getPageNumber() <= lastPageFromRecordCount - 2 && needsSandwichedNumber) {
      rtnList.add(new PagerInfo("..."));
    }

    // The last page in the Pager (zero-based page number used by Pager).
    // If 10 pages were shown (5 records each) but all records were deleted after display
    // and the user clicks page 10, the Pager returns page 10 as the last page
    // even though no records exist at that page number.
    int lastPage = lastPageFromRecordCount > pageRequest.getPageNumber() ? lastPageFromRecordCount
        : pageRequest.getPageNumber();

    // Last page.
    rtnList.add(new PagerInfo(Integer.toString(lastPage + 1),
        pageRequest.getPageNumber() == lastPage, lastPage));

    // Next cell.
    // Clickable when the current page is not the last page.
    rtnList.add(pageRequest.getPageNumber() != lastPage
        ? new PagerInfo(labelNext, false, pageRequest.getPageNumber() + 1)
        : new PagerInfo(labelNext));

    return rtnList;
  }

  /**
   * Is used for search result records display like "6-10 / 15".
   */
  public String getLinesInScreen() {
    // When there are zero records.
    int numRec = java.util.Objects.requireNonNull(numberOfRecords);
    if (numRec == 0) {
      return "";

      // When displaying beyond the last page due to a bug.
      // (Planned to fix, but implemented to avoid errors if this occurs.)
    } else if (numRec / recordsInScreen < page) {
      return "( - / " + numRec + ")";
    }

    int min = page * recordsInScreen + 1;
    int normalMax = (page + 1) * recordsInScreen;
    int max = normalMax > numRec ? numRec : normalMax;
    return "( " + min + " - " + max + " / " + numRec + " )";
  }

  @Override
  protected List<String> getNotEmptyItemPropertyPathList(HtmlItemContainer rootRecord,
      String loginState, @Nullable RolesAndAuthoritiesBean bean) {
    if (bean == null) {
      return new java.util.ArrayList<>();
    }
    return rootRecord.getNotEmptyItemPropertyPathList(loginState, bean);
  }
}
